package ke.ac.kisii.library.mapper.category;

import ke.ac.kisii.library.dto.request.CategoryInput;
import ke.ac.kisii.library.dto.response.CategoryResponse;
import ke.ac.kisii.library.entity.category.Category;
import org.springframework.stereotype.Service;

@Service
public class CategoryMapper {

    public CategoryResponse toResponse(Category category) {
        return new CategoryResponse(category.getId(), category.getName(), category.getDescription());
    }

    public Category toEntity(CategoryInput input) {
        Category category = new Category();
        category.setName(input.name().trim());
        category.setDescription(input.description());
        return category;
    }
}