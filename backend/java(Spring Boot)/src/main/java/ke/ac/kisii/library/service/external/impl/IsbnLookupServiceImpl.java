package ke.ac.kisii.library.service.external.impl;

import ke.ac.kisii.library.adapter.isbn.IsbnLookupClient;
import ke.ac.kisii.library.dto.request.BookInput;
import ke.ac.kisii.library.exception.NotFoundException;
import ke.ac.kisii.library.service.external.IsbnLookupService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class IsbnLookupServiceImpl implements IsbnLookupService {

    private final IsbnLookupClient client;

    @Override
    public BookInput lookupBookByIsbn(String isbn) {
        // Hyphens and spaces are formatting. A malformed ISBN simply matches nothing (404 is the only documented miss).
        String normalized = isbn == null ? "" : isbn.replaceAll("[\\s-]", "").toUpperCase();
        return client.lookup(normalized)
                .orElseThrow(() -> new NotFoundException("No book was found for ISBN " + isbn));
    }
}