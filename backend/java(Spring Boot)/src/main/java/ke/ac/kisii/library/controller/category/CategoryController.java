package ke.ac.kisii.library.controller.category;

import jakarta.validation.Valid;
import ke.ac.kisii.library.dto.request.CategoryInput;
import ke.ac.kisii.library.dto.response.CategoryResponse;
import ke.ac.kisii.library.security.Access;
import ke.ac.kisii.library.service.category.CategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    /** Public read; returns a plain array, not a paged object. */
    @GetMapping
    public List<CategoryResponse> listCategories() {
        return categoryService.listCategories();
    }

    /** Librarian only: recommended handling of decision D-07. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(Access.LIBRARIAN)
    public CategoryResponse createCategory(@Valid @RequestBody CategoryInput input) {
        return categoryService.createCategory(input);
    }

    @GetMapping("/{categoryId}")
    public CategoryResponse getCategory(@PathVariable Long categoryId) {
        return categoryService.getCategory(categoryId);
    }
}