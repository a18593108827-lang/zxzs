package com.example.hs.service;

import com.example.hs.dto.request.CreateFolderRequest;
import com.example.hs.dto.request.MoveFolderRequest;
import com.example.hs.dto.request.UpdateFolderRequest;
import com.example.hs.dto.response.FolderNode;
import com.example.hs.entity.KbFolder;

import java.util.List;

public interface KbFolderService {

    KbFolder create(CreateFolderRequest request);

    KbFolder update(Long id, UpdateFolderRequest request);

    KbFolder move(Long id, MoveFolderRequest request);

    void delete(Long id);

    List<FolderNode> tree();

    List<KbFolder> listByParent(Long parentId);
}
