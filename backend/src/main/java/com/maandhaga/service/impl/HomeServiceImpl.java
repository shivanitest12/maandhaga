package com.maandhaga.service.impl;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.maandhaga.dto.response.CategoryDto;
import com.maandhaga.dto.response.HomeDto;
import com.maandhaga.dto.response.ProductCardDto;
import com.maandhaga.entity.Banner;
import com.maandhaga.entity.Category;
import com.maandhaga.entity.CollectionProduct;
import com.maandhaga.entity.HomepageSection;
import com.maandhaga.entity.Product;
import com.maandhaga.entity.ProductCollection;
import com.maandhaga.entity.Testimonial;
import com.maandhaga.entity.enums.Audience;
import com.maandhaga.entity.enums.BannerPlacement;
import com.maandhaga.entity.enums.ProductStatus;
import com.maandhaga.mapper.CatalogMapper;
import com.maandhaga.repository.BannerRepository;
import com.maandhaga.repository.CatalogLookupRepository;
import com.maandhaga.repository.CategoryRepository;
import com.maandhaga.repository.CollectionProductRepository;
import com.maandhaga.repository.HomepageSectionRepository;
import com.maandhaga.repository.ProductCollectionRepository;
import com.maandhaga.repository.TestimonialRepository;
import com.maandhaga.service.CatalogQueryService;
import com.maandhaga.service.HomeService;

@Service
@Transactional(readOnly = true)
public class HomeServiceImpl implements HomeService {

    private static final Logger log = LoggerFactory.getLogger(HomeServiceImpl.class);
    private static final int DEFAULT_LIMIT = 8;
    private static final int MAX_LIMIT = 24;
    private static final int COLLECTION_PRODUCTS = 8;

    private final BannerRepository bannerRepository;
    private final HomepageSectionRepository sectionRepository;
    private final CategoryRepository categoryRepository;
    private final ProductCollectionRepository collectionRepository;
    private final CollectionProductRepository collectionProductRepository;
    private final TestimonialRepository testimonialRepository;
    private final CatalogLookupRepository lookupRepository;
    private final CatalogQueryService queryService;
    private final CatalogMapper mapper;
    private final ObjectMapper objectMapper;

    public HomeServiceImpl(BannerRepository bannerRepository, HomepageSectionRepository sectionRepository,
            CategoryRepository categoryRepository, ProductCollectionRepository collectionRepository,
            CollectionProductRepository collectionProductRepository, TestimonialRepository testimonialRepository,
            CatalogLookupRepository lookupRepository, CatalogQueryService queryService, CatalogMapper mapper,
            ObjectMapper objectMapper) {
        this.bannerRepository = bannerRepository;
        this.sectionRepository = sectionRepository;
        this.categoryRepository = categoryRepository;
        this.collectionRepository = collectionRepository;
        this.collectionProductRepository = collectionProductRepository;
        this.testimonialRepository = testimonialRepository;
        this.lookupRepository = lookupRepository;
        this.queryService = queryService;
        this.mapper = mapper;
        this.objectMapper = objectMapper;
    }

    @Override
    public HomeDto home(Audience audience) {
        Instant now = Instant.now();
        List<HomeDto.BannerDto> hero = banners(BannerPlacement.HERO, now, audience);
        List<HomeDto.BannerDto> festiveBanners = banners(BannerPlacement.FESTIVE, now, audience);
        List<HomeDto.BannerDto> promo = banners(BannerPlacement.PROMO, now, audience);

        List<HomeDto.Section> sections = new ArrayList<>();
        for (HomepageSection s : sectionRepository.findByVisibleTrueOrderBySortOrderAscIdAsc()) {
            JsonNode config = parse(s.getConfig());
            int limit = limit(config);
            Object data = switch (s.getSectionKey()) {
                case "categories" -> mix(audience, a -> categories(limit, a));
                case "new_arrivals" -> first(limit, mix(audience, a -> queryService.newArrivals(limit, a)));
                case "best_sellers" -> first(limit, mix(audience, a -> queryService.bestSellers(limit, a)));
                case "collections" -> collections(limit, audience);
                case "festive" -> new HomeDto.FestiveData(festiveBanners,
                        first(limit, mix(audience, a -> queryService.festive(limit, a))));
                // the testimonials talk about women's wear
                case "testimonials" -> audience == Audience.MEN ? List.of() : testimonials(limit);
                default -> Map.of();
            };
            sections.add(new HomeDto.Section(s.getSectionKey(), s.getTitle(), s.getSubtitle(), s.getSortOrder(),
                    config, data));
        }
        return new HomeDto(hero, festiveBanners, promo, sections);
    }

    /** One audience: its own items. No audience: women's and men's alternating, so both are visible. */
    private static <T> List<T> mix(Audience audience, Function<Audience, List<T>> load) {
        if (audience != null) {
            return load.apply(audience);
        }
        List<T> women = load.apply(Audience.WOMEN);
        List<T> men = load.apply(Audience.MEN);
        List<T> mixed = new ArrayList<>(women.size() + men.size());
        for (int i = 0; i < Math.max(women.size(), men.size()); i++) {
            if (i < women.size()) {
                mixed.add(women.get(i));
            }
            if (i < men.size()) {
                mixed.add(men.get(i));
            }
        }
        return mixed;
    }

    private static <T> List<T> first(int limit, List<T> items) {
        return items.subList(0, Math.min(limit, items.size()));
    }

    /** A banner is a men's banner when its button leads to the men's shop; all others belong to the women's side. */
    private List<HomeDto.BannerDto> banners(BannerPlacement placement, Instant now, Audience audience) {
        return bannerRepository.findLive(placement, now).stream()
                .filter(b -> audience == null || (audience == Audience.MEN) == isForMen(b))
                .map(this::toBanner).toList();
    }

    private static boolean isForMen(Banner b) {
        return b.getCta1Url() != null && b.getCta1Url().contains("for=men");
    }

    private HomeDto.BannerDto toBanner(Banner b) {
        return new HomeDto.BannerDto(b.getId(), b.getPlacement().name(), b.getTitle(), b.getSubtitle(),
                b.getCta1Label(), b.getCta1Url(), b.getCta2Label(), b.getCta2Url(), b.getImageUrl(),
                b.getMobileImageUrl(), b.getTextPosition().name());
    }

    private List<CategoryDto> categories(int limit, Audience audience) {
        List<Category> list = categoryRepository.findByActiveTrueAndShowOnHomeTrueOrderBySortOrderAscNameAsc();
        Map<Long, Long> counts = new HashMap<>();
        for (Object[] row : lookupRepository.countByCategoryForStatus(ProductStatus.ACTIVE)) {
            counts.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
        }
        return list.stream().filter(c -> c.getAudience() == audience).limit(limit)
                .map(c -> mapper.toCategory(c, counts.getOrDefault(c.getId(), 0L), List.of()))
                .toList();
    }

    private List<HomeDto.CollectionDto> collections(int limit, Audience audience) {
        List<HomeDto.CollectionDto> result = new ArrayList<>();
        for (ProductCollection c : collectionRepository.findByActiveTrueOrderBySortOrderAscIdAsc()) {
            if (result.size() >= limit) {
                break;
            }
            List<Product> products = collectionProductRepository
                    .findByCollectionIdOrderBySortOrderAscIdAsc(c.getId()).stream()
                    .map(CollectionProduct::getProduct)
                    .filter(p -> p.getStatus() == ProductStatus.ACTIVE)
                    .filter(p -> audience == null || p.getCategory().getAudience() == audience)
                    .limit(COLLECTION_PRODUCTS)
                    .toList();
            if (audience != null && products.isEmpty()) {
                continue; // a collection of the other side only
            }
            List<ProductCardDto> cards = queryService.toCards(products);
            result.add(new HomeDto.CollectionDto(c.getId(), c.getName(), c.getSlug(), c.getDescription(),
                    c.getImageUrl(), cards));
        }
        return result;
    }

    private List<HomeDto.TestimonialDto> testimonials(int limit) {
        return testimonialRepository.findByActiveTrueOrderBySortOrderAscIdAsc().stream().limit(limit)
                .map(this::toTestimonial).toList();
    }

    private HomeDto.TestimonialDto toTestimonial(Testimonial t) {
        return new HomeDto.TestimonialDto(t.getId(), t.getCustomerName(), t.getLocation(), t.getQuote(),
                t.getRating(), t.getAvatarUrl());
    }

    private JsonNode parse(String json) {
        if (json == null || json.isBlank()) {
            return objectMapper.createObjectNode();
        }
        try {
            return objectMapper.readTree(json);
        } catch (Exception e) {
            log.warn("Ignoring malformed homepage section config: {}", e.getMessage());
            return objectMapper.createObjectNode();
        }
    }

    private static int limit(JsonNode config) {
        JsonNode n = config == null ? null : config.get("limit");
        if (n == null || !n.canConvertToInt()) {
            return DEFAULT_LIMIT;
        }
        return Math.max(1, Math.min(n.asInt(), MAX_LIMIT));
    }
}
