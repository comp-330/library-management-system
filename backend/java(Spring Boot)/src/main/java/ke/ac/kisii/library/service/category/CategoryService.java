package ke.ac.kisii.library.service.category;

import ke.ac.kisii.library.dto.request.CategoryInput;
import ke.ac.kisii.library.dto.response.CategoryResponse;

import java.util.List;

public interface CategoryService {

    List<CategoryResponse> listCategories();

    /** Duplicate name: ConflictException (409). */
    CategoryResponse createCategory(CategoryInput input);

    CategoryResponse getCategory(Long categoryId);
}