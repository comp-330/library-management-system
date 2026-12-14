package ke.ac.kisii.library.service.category.impl;

import ke.ac.kisii.library.dto.request.CategoryInput;
import ke.ac.kisii.library.dto.response.CategoryResponse;
import ke.ac.kisii.library.exception.ConflictException;
import ke.ac.kisii.library.exception.ErrorCode;
import ke.ac.kisii.library.exception.NotFoundException;
import ke.ac.kisii.library.mapper.category.CategoryMapper;
import ke.ac.kisii.library.repository.category.CategoryRepository;
import ke.ac.kisii.library.service.category.CategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CategoryServiceImpl implements CategoryService {

    private final CategoryRepository categories;
    private final CategoryMapper mapper;

    @Override
    public List<CategoryResponse> listCategories() {
        return categories.findAllByOrderByNameAsc().stream().map(mapper::toResponse).toList();
    }

    @Override
    @Transactional
    public CategoryResponse createCategory(CategoryInput input) {
        String name = input.name().trim();
        if (categories.existsByNameIgnoreCase(name)) {
            throw duplicate();
        }
        try {
            return mapper.toResponse(categories.saveAndFlush(mapper.toEntity(input)));
        } catch (DataIntegrityViolationException ex) {
            throw duplicate();
        }
    }

    @Override
    public CategoryResponse getCategory(Long categoryId) {
        return categories.findById(categoryId)
                .map(mapper::toResponse)
                .orElseThrow(() -> NotFoundException.of("Category", categoryId));
    }

    private static ConflictException duplicate() {
        return new ConflictException(ErrorCode.DUPLICATE_NAME, "A category with this name already exists");
    }
}