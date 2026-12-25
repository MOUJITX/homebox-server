package com.moujitx.homebox.server.dto.response;

import com.moujitx.homebox.server.entity.TripAttachment;
import com.moujitx.homebox.server.util.OssUrlBuilder;
import lombok.Getter;

@Getter
public class TripAttachmentResponse {

    private Long id;
    private Long fileId;
    private String originalFilename;
    private String contentType;
    private long fileSize;
    private String url;

    public static TripAttachmentResponse from(TripAttachment attachment) {
        TripAttachmentResponse r = new TripAttachmentResponse();
        r.id = attachment.getId();
        r.fileId = attachment.getFile().getId();
        r.originalFilename = attachment.getFile().getOriginalFilename();
        r.contentType = attachment.getFile().getContentType();
        r.fileSize = attachment.getFile().getFileSize();
        r.url = OssUrlBuilder.build(attachment.getFile().getStoredFilename(), attachment.getFile().getOriginalFilename());
        return r;
    }
}
