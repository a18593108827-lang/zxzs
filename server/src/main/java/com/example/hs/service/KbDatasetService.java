package com.example.hs.service;

import com.example.hs.dto.request.CreateDatasetRequest;
import com.example.hs.dto.request.UpdateDatasetRequest;
import com.example.hs.dto.response.DatasetPickVO;
import com.example.hs.entity.KbDataset;

import java.util.List;

public interface KbDatasetService {

    KbDataset create(CreateDatasetRequest request);

    KbDataset update(Long id, UpdateDatasetRequest request);

    void delete(Long id);

    KbDataset get(Long id);

    List<KbDataset> listByFolder(Long folderId);

    List<DatasetPickVO> listMine(String keyword);

    List<Long> validateOwnership(List<Long> datasetIds);
}
