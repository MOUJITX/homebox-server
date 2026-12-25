package com.moujitx.homebox.server.dto.response;

import com.moujitx.homebox.server.entity.TripPicture;
import com.moujitx.homebox.server.util.OssUrlBuilder;
import lombok.Getter;

@Getter
public class TripPictureResponse {

    private Long id;
    private Long fileId;
    private String originalFilename;
    private String contentType;
    private long fileSize;
    private String url;

    public static TripPictureResponse from(TripPicture picture) {
        TripPictureResponse r = new TripPictureResponse();
        r.id = picture.getId();
        r.fileId = picture.getFile().getId();
        r.originalFilename = picture.getFile().getOriginalFilename();
        r.contentType = picture.getFile().getContentType();
        r.fileSize = picture.getFile().getFileSize();
        r.url = OssUrlBuilder.build(picture.getFile().getStoredFilename(), picture.getFile().getOriginalFilename());
        return r;
    }
}
