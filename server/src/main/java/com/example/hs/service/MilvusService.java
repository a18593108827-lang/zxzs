package com.example.hs.service;

import com.example.hs.common.ResultCode;
import com.example.hs.config.MilvusProperties;
import com.example.hs.exception.BusinessException;
import io.milvus.client.MilvusServiceClient;
import io.milvus.common.clientenum.ConsistencyLevelEnum;
import io.milvus.grpc.DataType;
import io.milvus.grpc.DescribeCollectionResponse;
import io.milvus.grpc.FieldSchema;
import io.milvus.grpc.FlushResponse;
import io.milvus.grpc.MutationResult;
import io.milvus.param.IndexType;
import io.milvus.param.MetricType;
import io.milvus.param.R;
import io.milvus.param.collection.CreateCollectionParam;
import io.milvus.param.collection.DescribeCollectionParam;
import io.milvus.param.collection.DropCollectionParam;
import io.milvus.param.collection.FieldType;
import io.milvus.param.collection.FlushParam;
import io.milvus.param.collection.HasCollectionParam;
import io.milvus.param.collection.LoadCollectionParam;
import io.milvus.param.dml.DeleteParam;
import io.milvus.param.dml.InsertParam;
import io.milvus.param.dml.SearchParam;
import io.milvus.param.index.CreateIndexParam;
import io.milvus.response.SearchResultsWrapper;
import io.milvus.grpc.SearchResults;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Milvus 向量数据库服务类
 * 负责集合的初始化、数据的插入、搜索和删除操作
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MilvusService {

    private final MilvusServiceClient client;
    private final MilvusProperties properties;

    /**
     * 初始化 Milvus 集合
     * 检查集合是否存在，如果存在则检查维度是否一致，不一致则重建集合
     * 如果不存在则创建新集合并建立索引
     */
    @PostConstruct
    public void initCollection() {
        try {
            String name = properties.getCollection();
            // 检查集合是否存在
            Boolean exists = client.hasCollection(HasCollectionParam.newBuilder()
                    .withCollectionName(name).build()).getData();
            if (exists != null && exists) {
                // 获取集合描述信息，检查 embedding 字段的维度
                R<DescribeCollectionResponse> desc = client.describeCollection(DescribeCollectionParam.newBuilder()
                        .withCollectionName(name).build());
                int existingDim = -1;
                if (desc.getStatus() == R.Status.Success.getCode() && desc.getData() != null) {
                    for (FieldSchema f : desc.getData().getSchema().getFieldsList()) {
                        if ("embedding".equals(f.getName())) {
                            existingDim = f.getTypeParamsList().stream()
                                    .filter(kv -> "dim".equals(kv.getKey()))
                                    .map(kv -> Integer.parseInt(kv.getValue()))
                                    .findFirst().orElse(-1);
                            break;
                        }
                    }
                }
                // 如果维度不一致，删除旧集合并重新创建
                if (existingDim != properties.getDim()) {
                    log.warn("Milvus collection {} 维度不一致 existing={}, configured={}，重建 collection",
                            name, existingDim, properties.getDim());
                    client.dropCollection(DropCollectionParam.newBuilder()
                            .withCollectionName(name).build());
                } else {
                    // 维度一致，直接加载集合
                    client.loadCollection(LoadCollectionParam.newBuilder()
                            .withCollectionName(name).build());
                    return;
                }
            }
            // 定义集合字段结构
            List<FieldType> fields = List.of(
                    FieldType.newBuilder().withName("id").withDataType(DataType.Int64)
                            .withPrimaryKey(true).withAutoID(true).build(),
                    FieldType.newBuilder().withName("dataset_id").withDataType(DataType.Int64).build(),
                    FieldType.newBuilder().withName("file_id").withDataType(DataType.Int64).build(),
                    FieldType.newBuilder().withName("chunk_index").withDataType(DataType.Int32).build(),
                    FieldType.newBuilder().withName("content").withDataType(DataType.VarChar)
                            .withMaxLength(8000).build(),
                    FieldType.newBuilder().withName("embedding").withDataType(DataType.FloatVector)
                            .withDimension(properties.getDim()).build());
            // 创建集合
            client.createCollection(CreateCollectionParam.newBuilder()
                    .withCollectionName(name)
                    .withFieldTypes(fields)
                    .withConsistencyLevel(ConsistencyLevelEnum.STRONG)
                    .build());
            // 创建向量索引
            client.createIndex(CreateIndexParam.newBuilder()
                    .withCollectionName(name)
                    .withFieldName("embedding")
                    .withIndexType(IndexType.HNSW)
                    .withMetricType(MetricType.COSINE)
                    .withExtraParam("{\"M\":16,\"efConstruction\":200}")
                    .build());
            // 加载集合到内存
            client.loadCollection(LoadCollectionParam.newBuilder()
                    .withCollectionName(name).build());
        } catch (Exception e) {
            log.warn("Milvus 初始化失败: {}", e.getMessage());
        }
    }

    /**
     * 向 Milvus 集合中插入数据
     *
     * @param datasetId 数据集ID
     * @param fileId 文件ID
     * @param contents 文本内容列表
     * @param vectors 向量数据列表
     */
    public void insert(Long datasetId, Long fileId, List<String> contents, List<float[]> vectors) {
        if (contents == null || contents.isEmpty()) {
            return;
        }
        int n = contents.size();
        // 检查向量数量与文本数量是否一致
        if (vectors == null || vectors.size() != n) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "向量数量与文本数量不一致");
        }
        int expectDim = properties.getDim();
        // 检查每个向量的维度是否正确
        for (int i = 0; i < n; i++) {
            float[] v = vectors.get(i);
            if (v == null || v.length != expectDim) {
                throw new BusinessException(ResultCode.SYSTEM_ERROR,
                        "向量维度不匹配，期望 " + expectDim + " 实际 " + (v == null ? 0 : v.length));
            }
        }
        // 构造插入数据
        List<Long> datasetIds = new ArrayList<>(n);
        List<Long> fileIds = new ArrayList<>(n);
        List<Integer> chunkIndices = new ArrayList<>(n);
        List<List<Float>> embeddings = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            datasetIds.add(datasetId);
            fileIds.add(fileId);
            chunkIndices.add(i);
            float[] v = vectors.get(i);
            List<Float> list = new ArrayList<>(v.length);
            for (float f : v) {
                list.add(f);
            }
            embeddings.add(list);
        }
        List<InsertParam.Field> fields = List.of(
                new InsertParam.Field("dataset_id", datasetIds),
                new InsertParam.Field("file_id", fileIds),
                new InsertParam.Field("chunk_index", chunkIndices),
                new InsertParam.Field("content", contents),
                new InsertParam.Field("embedding", embeddings));
        // 执行插入操作
        R<MutationResult> r = client.insert(InsertParam.newBuilder()
                .withCollectionName(properties.getCollection())
                .withFields(fields)
                .build());
        if (r.getStatus() != R.Status.Success.getCode()) {
            log.error("Milvus insert 失败 status={} msg={}", r.getStatus(), r.getMessage());
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "Milvus 写入失败: " + r.getMessage());
        }
        long insertCnt = r.getData() == null ? 0 : r.getData().getInsertCnt();
        log.info("Milvus insert 成功 datasetId={} fileId={} count={}", datasetId, fileId, insertCnt);
        // 刷新数据确保持久化
        R<FlushResponse> fr = client.flush(FlushParam.newBuilder()
                .withCollectionNames(List.of(properties.getCollection()))
                .build());
        if (fr.getStatus() != R.Status.Success.getCode()) {
            log.warn("Milvus flush 失败 status={} msg={}", fr.getStatus(), fr.getMessage());
        }
    }

    /**
     * 在 Milvus 集合中搜索相似向量
     *
     * @param queryVec 查询向量
     * @param datasetIds 限制搜索的数据集ID列表
     * @param topK 返回结果数量
     * @param scoreThreshold 分数阈值，低于此分数的结果将被过滤
     * @return 搜索结果列表
     */
    public List<SearchHit> search(float[] queryVec, List<Long> datasetIds, int topK, double scoreThreshold) {
        if (queryVec == null || datasetIds == null || datasetIds.isEmpty() || topK <= 0) {
            return List.of();
        }
        // 将 float[] 转换为 List<Float>
        List<Float> query = new ArrayList<>(queryVec.length);
        for (float f : queryVec) {
            query.add(f);
        }
        // 构建过滤表达式，限制搜索范围
        String expr = "dataset_id in [" + datasetIds.stream().map(String::valueOf)
                .reduce((a, b) -> a + "," + b).orElse("") + "]";
        // 构建搜索参数
        SearchParam param = SearchParam.newBuilder()
                .withCollectionName(properties.getCollection())
                .withMetricType(MetricType.COSINE)
                .withTopK(topK)
                .withVectors(List.of(query))
                .withVectorFieldName("embedding")
                .withExpr(expr)
                .withOutFields(List.of("dataset_id", "file_id", "chunk_index", "content"))
                .withParams("{\"ef\":64}")
                .build();
        // 执行搜索
        R<SearchResults> r = client.search(param);
        if (r.getStatus() != R.Status.Success.getCode()) {
            log.warn("Milvus search 失败 status={} msg={}", r.getStatus(), r.getMessage());
            return List.of();
        }
        // 解析搜索结果
        SearchResultsWrapper wrapper = new SearchResultsWrapper(r.getData().getResults());
        List<SearchResultsWrapper.IDScore> scores = wrapper.getIDScore(0);
        List<?> datasetIdCol = wrapper.getFieldData("dataset_id", 0);
        List<?> fileIdCol = wrapper.getFieldData("file_id", 0);
        List<?> chunkIdxCol = wrapper.getFieldData("chunk_index", 0);
        List<?> contentCol = wrapper.getFieldData("content", 0);
        List<SearchHit> hits = new ArrayList<>(scores.size());
        for (int i = 0; i < scores.size(); i++) {
            float score = scores.get(i).getScore();
            // 过滤低于阈值的分数
            if (score < scoreThreshold) {
                continue;
            }
            SearchHit hit = new SearchHit();
            hit.setScore(score);
            hit.setDatasetId(((Number) datasetIdCol.get(i)).longValue());
            hit.setFileId(((Number) fileIdCol.get(i)).longValue());
            hit.setChunkIndex(((Number) chunkIdxCol.get(i)).intValue());
            hit.setContent(String.valueOf(contentCol.get(i)));
            hits.add(hit);
        }
        return hits;
    }

    /**
     * 搜索结果实体类
     */
    @lombok.Data
    public static class SearchHit {
        private Long datasetId;
        private Long fileId;
        private Integer chunkIndex;
        private String content;
        private Float score;
    }

    /**
     * 根据文件ID删除数据
     *
     * @param fileId 文件ID
     */
    public void deleteByFile(Long fileId) {
        try {
            client.delete(DeleteParam.newBuilder()
                    .withCollectionName(properties.getCollection())
                    .withExpr("file_id == " + fileId)
                    .build());
        } catch (Exception e) {
            log.warn("Milvus 删除失败 fileId={}: {}", fileId, e.getMessage());
        }
    }

    /**
     * 根据数据集ID删除数据
     *
     * @param datasetId 数据集ID
     */
    public void deleteByDataset(Long datasetId) {
        try {
            client.delete(DeleteParam.newBuilder()
                    .withCollectionName(properties.getCollection())
                    .withExpr("dataset_id == " + datasetId)
                    .build());
        } catch (Exception e) {
            log.warn("Milvus 删除失败 datasetId={}: {}", datasetId, e.getMessage());
        }
    }
}
