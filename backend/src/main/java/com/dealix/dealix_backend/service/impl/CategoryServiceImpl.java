
package com.dealix.dealix_backend.service.impl;

import com.dealix.dealix_backend.dto.request.CategoryRequest;
import com.dealix.dealix_backend.dto.response.CategoryResponse;
import com.dealix.dealix_backend.entity.Category;
import com.dealix.dealix_backend.repository.CategoryRepository;
import com.dealix.dealix_backend.service.CategoryService;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;

@Service
@Transactional
public class CategoryServiceImpl implements CategoryService {

    private final CategoryRepository categoryRepository;

    public CategoryServiceImpl(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CategoryResponse> getAllCategories() {

        return categoryRepository
                .findAllByIsActiveTrueOrderByNameAsc()
                .stream()
                .map(CategoryResponse::from)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public CategoryResponse getCategoryById(Long id) {

        Category category = categoryRepository
                .findByIdAndIsActiveTrue(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Category not found"
                ));

        return CategoryResponse.from(category);
    }

    @Override
    public CategoryResponse createCategory(CategoryRequest request) {

        String slug = normalizeSlug(request.slug());

        if (categoryRepository.existsBySlug(slug)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Category slug already exists"
            );
        }

        Category category = new Category(
                request.name().trim(),
                slug,
                request.description()
        );

        Category savedCategory = categoryRepository.save(category);

        return CategoryResponse.from(savedCategory);
    }

    @Override
    public CategoryResponse updateCategory(Long id, CategoryRequest request) {

        Category category = categoryRepository
                .findByIdAndIsActiveTrue(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Category not found"
                ));

        String slug = normalizeSlug(request.slug());

        if (categoryRepository.existsBySlugAndIdNot(slug, id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Category slug already exists"
            );
        }

        category.updateDetails(
                request.name().trim(),
                slug,
                request.description()
        );

        Category updatedCategory = categoryRepository.save(category);

        return CategoryResponse.from(updatedCategory);
    }

    @Override
    public void deleteCategory(Long id) {

        Category category = categoryRepository
                .findByIdAndIsActiveTrue(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Category not found"
                ));

        category.deactivate();

        categoryRepository.save(category);
    }

    private String normalizeSlug(String slug) {
        return slug.trim().toLowerCase(Locale.ROOT);
    }
}
