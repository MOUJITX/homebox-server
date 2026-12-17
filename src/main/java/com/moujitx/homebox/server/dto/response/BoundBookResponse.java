package com.moujitx.homebox.server.dto.response;

import com.moujitx.homebox.server.entity.Book;
import com.moujitx.homebox.server.entity.BookInvoice;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class BoundBookResponse {

    private Long id;
    private Long bookId;
    private String title;
    private String author;
    private String customBarcode;

    public static BoundBookResponse from(BookInvoice binding) {
        Book book = binding.getBook();
        return new BoundBookResponse(
                binding.getId(),
                book.getId(),
                book.getTitle(),
                book.getAuthor(),
                book.getCustomBarcode());
    }
}
