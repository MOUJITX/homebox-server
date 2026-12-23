package com.moujitx.homebox.server.mcp.provider;

import com.moujitx.homebox.server.dto.request.CreateBookRequest;
import com.moujitx.homebox.server.dto.request.UpdateBookRequest;
import com.moujitx.homebox.server.dto.response.BookDetailResponse;
import com.moujitx.homebox.server.entity.BookCategory;
import com.moujitx.homebox.server.entity.BookLocation;
import com.moujitx.homebox.server.entity.BookSeries;
import com.moujitx.homebox.server.enums.McpScope;
import com.moujitx.homebox.server.mcp.*;
import com.moujitx.homebox.server.repository.BookCategoryRepository;
import com.moujitx.homebox.server.repository.BookLocationRepository;
import com.moujitx.homebox.server.repository.BookSeriesRepository;
import com.moujitx.homebox.server.service.BookService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.util.*;

@Component
@RequiredArgsConstructor
public class BookMcpToolProvider implements McpToolProvider, McpDeleteHandler {

    private final BookService bookService;
    private final BookCategoryRepository categoryRepository;
    private final BookLocationRepository locationRepository;
    private final BookSeriesRepository seriesRepository;

    @Override
    public List<McpToolDefinition> getTools() {
        return List.of(
                new McpToolDefinition(
                        "list_books",
                        "Lists books with optional search, category, location, series, and reading status filters.",
                        "books",
                        "READ",
                        Set.of(McpScope.BOOKS_READ.getCode()),
                        McpSchemaBuilder.object()
                                .string("search", "Search keyword (title, author, ISBN, publisher)")
                                .integer("categoryId", "Book category ID")
                                .string("categoryName", "Book category name (auto-resolved)")
                                .integer("locationId", "Bookshelf location ID")
                                .string("locationName", "Bookshelf location name (auto-resolved)")
                                .integer("seriesId", "Book series ID")
                                .string("seriesName", "Book series name (auto-resolved)")
                                .string("status", "Book status (e.g. UNREAD, READING, READ)")
                                .integer("page", "Zero-based page index (default 0)")
                                .integer("size", "Page size (default 20, max 50)")
                                .build(),
                        (ctx, args) -> {
                            String search = McpArgs.str(args, "search");
                            Long categoryId = resolveCategoryId(args, false);
                            Long locationId = resolveLocationId(args, false);
                            Long seriesId = resolveSeriesId(args);
                            String status = McpArgs.str(args, "status");
                            int page = Math.max(0, McpArgs.intVal(args, "page", 0));
                            int size = Math.min(50, Math.max(1, McpArgs.intVal(args, "size", 20)));
                            return McpToolResult.of(bookService.getBooks(
                                    search, categoryId, locationId, seriesId, status,
                                    PageRequest.of(page, size, Sort.by("createdAt").descending())
                            ));
                        }
                ),
                new McpToolDefinition(
                        "get_book_detail",
                        "Gets full details of a book including child issues/volumes (if serialized), series, pictures, and linked invoices.",
                        "books",
                        "READ",
                        Set.of(McpScope.BOOKS_READ.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("id", "Book ID")
                                .build(),
                        (ctx, args) -> {
                            Long id = McpArgs.longRequired(args, "id");
                            BookDetailResponse detail = bookService.getBookById(id);
                            Map<String, Object> combined = new LinkedHashMap<>();
                            combined.put("book", detail);
                            combined.put("children", bookService.getChildren(id));
                            combined.put("invoices", bookService.getBookInvoices(id));
                            return McpToolResult.of(combined, String.valueOf(id), null, null);
                        }
                ),
                new McpToolDefinition(
                        "create_book",
                        "Creates a new book or serialized issue/volume. Supports categoryName and locationName auto-matching.",
                        "books",
                        "CREATE",
                        Set.of(McpScope.BOOKS_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .stringRequired("title", "Book title")
                                .string("author", "Author name")
                                .string("isbn", "ISBN")
                                .bool("serialized", "Whether this is a serialized/periodical parent entry")
                                .integer("parentId", "Parent book ID if adding an issue/volume")
                                .string("issueNumber", "Issue or volume number")
                                .string("publisher", "Publisher")
                                .string("publishDate", "Publish date (YYYY-MM-DD)")
                                .string("description", "Book description")
                                .integer("categoryId", "Book category ID (or provide categoryName)")
                                .string("categoryName", "Book category name (auto-matched)")
                                .integer("locationId", "Bookshelf location ID (or provide locationName)")
                                .string("locationName", "Bookshelf location name (auto-matched)")
                                .string("status", "Reading status (e.g. UNREAD, READING, READ)")
                                .string("purchaseDate", "Purchase date (YYYY-MM-DD)")
                                .number("purchasePrice", "Purchase price")
                                .string("note", "Notes")
                                .integerArray("seriesIds", "Optional list of series IDs")
                                .build(),
                        (ctx, args) -> {
                            CreateBookRequest req = new CreateBookRequest();
                            req.setTitle(McpArgs.strRequired(args, "title"));
                            req.setAuthor(McpArgs.str(args, "author"));
                            req.setIsbn(McpArgs.str(args, "isbn"));
                            req.setSerialized(Boolean.TRUE.equals(McpArgs.boolVal(args, "serialized")));
                            req.setParentId(McpArgs.longVal(args, "parentId"));
                            req.setIssueNumber(McpArgs.str(args, "issueNumber"));
                            req.setPublisher(McpArgs.str(args, "publisher"));
                            req.setPublishDate(McpArgs.date(args, "publishDate"));
                            req.setDescription(McpArgs.str(args, "description"));
                            req.setCategoryId(resolveCategoryId(args, true));
                            req.setLocationId(resolveLocationId(args, true));
                            req.setStatus(McpArgs.str(args, "status"));
                            req.setPurchaseDate(McpArgs.date(args, "purchaseDate"));
                            req.setPurchasePrice(McpArgs.decimal(args, "purchasePrice"));
                            req.setNote(McpArgs.str(args, "note"));
                            req.setSeriesIds(McpArgs.longList(args, "seriesIds"));

                            BookDetailResponse created = bookService.createBook(req);
                            return McpToolResult.of(created, String.valueOf(created.getId()), null, created);
                        }
                ),
                new McpToolDefinition(
                        "update_book",
                        "Updates an existing book by ID.",
                        "books",
                        "UPDATE",
                        Set.of(McpScope.BOOKS_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("id", "Book ID")
                                .string("title", "Book title")
                                .string("author", "Author name")
                                .string("isbn", "ISBN")
                                .bool("serialized", "Serialized flag")
                                .integer("parentId", "Parent book ID")
                                .string("issueNumber", "Issue number")
                                .string("publisher", "Publisher")
                                .string("publishDate", "Publish date (YYYY-MM-DD)")
                                .string("description", "Description")
                                .integer("categoryId", "Category ID")
                                .string("categoryName", "Category name")
                                .integer("locationId", "Location ID")
                                .string("locationName", "Location name")
                                .string("status", "Reading status")
                                .string("purchaseDate", "Purchase date (YYYY-MM-DD)")
                                .number("purchasePrice", "Purchase price")
                                .string("note", "Notes")
                                .integerArray("seriesIds", "Series IDs")
                                .build(),
                        (ctx, args) -> {
                            Long id = McpArgs.longRequired(args, "id");
                            BookDetailResponse before = bookService.getBookById(id);

                            UpdateBookRequest req = new UpdateBookRequest();
                            req.setTitle(McpArgs.str(args, "title"));
                            req.setAuthor(McpArgs.str(args, "author"));
                            req.setIsbn(McpArgs.str(args, "isbn"));
                            req.setSerialized(McpArgs.boolVal(args, "serialized"));
                            req.setParentId(McpArgs.longVal(args, "parentId"));
                            req.setIssueNumber(McpArgs.str(args, "issueNumber"));
                            req.setPublisher(McpArgs.str(args, "publisher"));
                            req.setPublishDate(McpArgs.date(args, "publishDate"));
                            req.setDescription(McpArgs.str(args, "description"));
                            req.setCategoryId(resolveCategoryId(args, false));
                            req.setLocationId(resolveLocationId(args, false));
                            req.setStatus(McpArgs.str(args, "status"));
                            req.setPurchaseDate(McpArgs.date(args, "purchaseDate"));
                            req.setPurchasePrice(McpArgs.decimal(args, "purchasePrice"));
                            req.setNote(McpArgs.str(args, "note"));
                            req.setSeriesIds(McpArgs.longList(args, "seriesIds"));

                            BookDetailResponse after = bookService.updateBook(id, req);
                            return McpToolResult.of(after, String.valueOf(id), before, after);
                        }
                )
        );
    }

    private Long resolveCategoryId(JsonNode args, boolean required) {
        Long id = McpArgs.longVal(args, "categoryId");
        if (id != null) return id;
        String name = McpArgs.str(args, "categoryName");
        if (name != null) {
            List<BookCategory> all = categoryRepository.findAll();
            return all.stream()
                    .filter(c -> c.getName() != null && c.getName().equalsIgnoreCase(name))
                    .map(BookCategory::getId)
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Book category not found: '" + name + "'. Available: "
                                    + all.stream().map(BookCategory::getName).toList()));
        }
        if (required) throw new IllegalArgumentException("Either categoryId or categoryName is required");
        return null;
    }

    private Long resolveLocationId(JsonNode args, boolean required) {
        Long id = McpArgs.longVal(args, "locationId");
        if (id != null) return id;
        String name = McpArgs.str(args, "locationName");
        if (name != null) {
            List<BookLocation> all = locationRepository.findAll();
            return all.stream()
                    .filter(l -> l.getName() != null && l.getName().equalsIgnoreCase(name))
                    .map(BookLocation::getId)
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Book location not found: '" + name + "'. Available: "
                                    + all.stream().map(BookLocation::getName).toList()));
        }
        if (required) throw new IllegalArgumentException("Either locationId or locationName is required");
        return null;
    }

    private Long resolveSeriesId(JsonNode args) {
        Long id = McpArgs.longVal(args, "seriesId");
        if (id != null) return id;
        String name = McpArgs.str(args, "seriesName");
        if (name != null) {
            List<BookSeries> all = seriesRepository.findAll();
            return all.stream()
                    .filter(s -> s.getName() != null && s.getName().equalsIgnoreCase(name))
                    .map(BookSeries::getId)
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Book series not found: '" + name + "'. Available: "
                                    + all.stream().map(BookSeries::getName).toList()));
        }
        return null;
    }

    @Override
    public String module() {
        return "book";
    }

    @Override
    public String requiredDeleteScope() {
        return McpScope.BOOKS_DELETE.getCode();
    }

    @Override
    public McpDeletePreview preview(Long id) {
        BookDetailResponse book = bookService.getBookById(id);
        var children = bookService.getChildren(id);
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("title", book.getTitle());
        details.put("author", book.getAuthor());
        details.put("isbn", book.getIsbn());
        details.put("category", book.getCategoryName());
        details.put("location", book.getLocationName());
        List<String> warnings = new ArrayList<>();
        if (!children.isEmpty()) {
            warnings.add("This book has " + children.size() + " child issue(s)/volume(s).");
        }
        return McpDeletePreview.allowed(book.getTitle(), details, warnings);
    }

    @Override
    public Object captureSnapshot(Long id) {
        return bookService.getBookById(id);
    }

    @Override
    public void executeDelete(Long id) {
        bookService.deleteBook(id);
    }
}
