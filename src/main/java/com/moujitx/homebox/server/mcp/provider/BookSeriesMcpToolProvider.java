package com.moujitx.homebox.server.mcp.provider;

import com.moujitx.homebox.server.dto.request.CreateBookSeriesRequest;
import com.moujitx.homebox.server.dto.request.UpdateBookSeriesRequest;
import com.moujitx.homebox.server.dto.response.BookSeriesResponse;
import com.moujitx.homebox.server.entity.BookSeries;
import com.moujitx.homebox.server.enums.McpScope;
import com.moujitx.homebox.server.exception.ResourceNotFoundException;
import com.moujitx.homebox.server.mcp.*;
import com.moujitx.homebox.server.repository.BookSeriesRepository;
import com.moujitx.homebox.server.service.BookSeriesService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class BookSeriesMcpToolProvider implements McpToolProvider, McpDeleteHandler {

    private final BookSeriesService bookSeriesService;
    private final BookSeriesRepository bookSeriesRepository;

    @Override
    public List<McpToolDefinition> getTools() {
        return List.of(
                new McpToolDefinition(
                        "list_book_series",
                        "Lists all book series / periodicals (for multi-volume books or serialized magazines).",
                        "books",
                        "READ",
                        Set.of(McpScope.BOOKS_READ.getCode()),
                        McpSchemaBuilder.object().build(),
                        (ctx, args) -> {
                            List<BookSeriesResponse> list = bookSeriesService.getAllSeries();
                            return McpToolResult.of(Map.of("count", list.size(), "items", list));
                        }
                ),
                new McpToolDefinition(
                        "create_book_series",
                        "Creates a new book series / periodical container.",
                        "books",
                        "CREATE",
                        Set.of(McpScope.BOOKS_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .stringRequired("name", "Series / periodical name")
                                .string("description", "Optional description")
                                .build(),
                        (ctx, args) -> {
                            CreateBookSeriesRequest req = new CreateBookSeriesRequest();
                            req.setName(McpArgs.strRequired(args, "name"));
                            req.setDescription(McpArgs.str(args, "description"));
                            BookSeriesResponse created = bookSeriesService.createSeries(req);
                            return McpToolResult.of(created, String.valueOf(created.getId()), null, created);
                        }
                ),
                new McpToolDefinition(
                        "update_book_series",
                        "Updates an existing book series by ID.",
                        "books",
                        "UPDATE",
                        Set.of(McpScope.BOOKS_WRITE.getCode()),
                        McpSchemaBuilder.object()
                                .integerRequired("id", "Book series ID")
                                .string("name", "Series name")
                                .string("description", "Series description")
                                .build(),
                        (ctx, args) -> {
                            Long id = McpArgs.longRequired(args, "id");
                            BookSeries existing = bookSeriesRepository.findById(id)
                                    .orElseThrow(() -> new ResourceNotFoundException("Book series not found with id: " + id));
                            BookSeriesResponse before = BookSeriesResponse.from(existing);
                            UpdateBookSeriesRequest req = new UpdateBookSeriesRequest();
                            req.setName(McpArgs.str(args, "name"));
                            if (args.has("description")) {
                                req.setDescription(McpArgs.str(args, "description") != null ? McpArgs.str(args, "description") : "");
                            }
                            BookSeriesResponse after = bookSeriesService.updateSeries(id, req);
                            return McpToolResult.of(after, String.valueOf(id), before, after);
                        }
                )
        );
    }

    @Override
    public String module() {
        return "book_series";
    }

    @Override
    public String requiredDeleteScope() {
        return McpScope.BOOKS_DELETE.getCode();
    }

    @Override
    public McpDeletePreview preview(Long id) {
        BookSeries series = bookSeriesRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Book series not found with id: " + id));
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("id", series.getId());
        details.put("name", series.getName());
        details.put("description", series.getDescription());
        return McpDeletePreview.allowed(series.getName(), details, List.of());
    }

    @Override
    public Object captureSnapshot(Long id) {
        BookSeries series = bookSeriesRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Book series not found with id: " + id));
        return BookSeriesResponse.from(series);
    }

    @Override
    public void executeDelete(Long id) {
        bookSeriesService.deleteSeries(id);
    }
}
