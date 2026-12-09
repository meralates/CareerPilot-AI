package com.careerpilot.network;

import com.careerpilot.common.BadRequestException;
import com.careerpilot.common.ResourceNotFoundException;
import com.careerpilot.network.dto.CategoryRequest;
import com.careerpilot.network.dto.CategoryResponse;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;

    private final com.careerpilot.common.CurrentUser currentUser;

    public CategoryService(CategoryRepository categoryRepository, com.careerpilot.common.CurrentUser currentUser) {
        this.categoryRepository = categoryRepository;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> list() {
        return categoryRepository.findAllByOwnerIdOrderByNameAsc(currentUser.id()).stream().map(CategoryResponse::from).toList();
    }

    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        if (categoryRepository.findByOwnerIdAndNameIgnoreCase(currentUser.id(), request.name()).isPresent()) {
            throw new BadRequestException("A category with this name already exists");
        }
        Category category = new Category();
        category.setOwnerId(currentUser.id());
        category.setName(request.name());
        return CategoryResponse.from(categoryRepository.save(category));
    }

    @Transactional
    public void delete(Long id) {
        Category category = categoryRepository
                .findByIdAndOwnerId(id, currentUser.id())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + id));
        categoryRepository.delete(category);
    }
}
