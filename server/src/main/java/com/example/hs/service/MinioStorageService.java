package com.example.hs.service;

import com.example.hs.config.MinioProperties;
import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.MakeBucketArgs;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.MinioClient;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.InputStream;

/**
 * MinIO 对象存储服务实现类
 * 提供文件的上传、下载和删除功能，并自动管理 Bucket 的创建。
 */
@Service
@RequiredArgsConstructor
public class MinioStorageService {

    private final MinioClient minioClient;
    private final MinioProperties properties;

    /**
     * 标记 Bucket 是否已检查/创建，使用 volatile 保证可见性
     */
    private volatile boolean bucketChecked = false;

    /**
     * 上传文件到 MinIO
     *
     * @param objectKey   对象键（文件名）
     * @param stream      文件输入流
     * @param size        文件大小
     * @param contentType 内容类型，如果为空则默认为 application/octet-stream
     * @throws Exception 上传过程中发生的异常
     */
    public void upload(String objectKey, InputStream stream, long size, String contentType) throws Exception {
        // 确保 Bucket 存在
        ensureBucket();
        minioClient.putObject(PutObjectArgs.builder()
                .bucket(properties.getBucket())
                .object(objectKey)
                .stream(stream, size, -1)
                .contentType(contentType == null ? "application/octet-stream" : contentType)
                .build());
    }

    /**
     * 确保配置的 Bucket 存在，如果不存在则创建
     * 使用 synchronized 保证线程安全，避免重复创建
     *
     * @throws Exception 检查或创建 Bucket 时发生的异常
     */
    private synchronized void ensureBucket() throws Exception {
        if (bucketChecked) {
            return;
        }
        boolean exists = minioClient.bucketExists(BucketExistsArgs.builder()
                .bucket(properties.getBucket()).build());
        if (!exists) {
            minioClient.makeBucket(MakeBucketArgs.builder()
                    .bucket(properties.getBucket()).build());
        }
        bucketChecked = true;
    }

    /**
     * 从 MinIO 下载文件
     *
     * @param objectKey 对象键（文件名）
     * @return 文件输入流
     * @throws Exception 下载过程中发生的异常
     */
    public InputStream download(String objectKey) throws Exception {
        return minioClient.getObject(GetObjectArgs.builder()
                .bucket(properties.getBucket())
                .object(objectKey)
                .build());
    }

    /**
     * 从 MinIO 删除文件
     * 如果删除失败，异常将被忽略
     *
     * @param objectKey 对象键（文件名）
     */
    public void remove(String objectKey) {
        try {
            minioClient.removeObject(RemoveObjectArgs.builder()
                    .bucket(properties.getBucket())
                    .object(objectKey)
                    .build());
        } catch (Exception ignored) {
            // 忽略删除异常
        }
    }
}
