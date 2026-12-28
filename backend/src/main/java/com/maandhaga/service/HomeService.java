package com.maandhaga.service;

import com.maandhaga.dto.response.HomeDto;
import com.maandhaga.entity.enums.Audience;

/**
 * Builds the storefront home aggregate straight from the schema repositories (banners, homepage_sections,
 * categories, collections, testimonials) and the catalog product-card queries. It does not use the CMS services.
 */
public interface HomeService {

    /** {@code audience}: only women's or men's content; null shows both, mixed. */
    HomeDto home(Audience audience);
}
