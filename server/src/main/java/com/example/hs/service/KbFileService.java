package com.example.hs.service;

import com.example.hs.entity.KbFile;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface KbFileService {

    KbFile upload(Long datasetId, MultipartFile file);

    void delete(Long id);

    List<KbFile> listByDataset(Long datasetId);
}
