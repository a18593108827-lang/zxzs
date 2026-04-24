<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox, type UploadRequestOptions, type UploadRawFile } from 'element-plus'
import {
  Plus,
  FolderAdd,
  Folder,
  FolderOpened,
  CaretRight,
  CaretBottom,
  Document,
  Delete,
  EditPen,
  UploadFilled
} from '@element-plus/icons-vue'
import { kbApi, type KbDataset, type KbFile, type KbFolder } from '@/api/kb'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const tree = ref<KbFolder[]>([])
const activeDataset = ref<KbDataset | null>(null)
const files = ref<KbFile[]>([])
const loadingFiles = ref(false)

const treeProps = {
  children: 'children',
  label: 'name'
}

onMounted(loadTree)

function flattenFolders(nodes: KbFolder[]): KbFolder[] {
  const out: KbFolder[] = []
  const walk = (arr: KbFolder[]) => {
    arr.forEach((n) => {
      out.push(n)
      if (n.children?.length) walk(n.children)
    })
  }
  walk(nodes)
  return out
}

async function loadTree() {
  const nodes = await kbApi.tree()
  const allFolders = flattenFolders(nodes)
  const datasetsByFolder = await Promise.all(
    allFolders.map(async (f) => ({
      folderId: f.id,
      datasets: await kbApi.listDatasets(f.id)
    }))
  )
  const datasetMap = new Map<number, KbDataset[]>(
    datasetsByFolder.map((x) => [x.folderId, x.datasets || []])
  )
  allFolders.forEach((f) => {
    f.datasets = datasetMap.get(f.id) || []
  })
  tree.value = nodes
}

async function addRootFolder() {
  const { value } = await ElMessageBox.prompt('文件夹名称', '新建文件夹').catch(() => ({ value: null as any }))
  if (!value) return
  await kbApi.createFolder({ parentId: null, name: value })
  ElMessage.success('已创建')
  loadTree()
}
async function addSubFolder(node: KbFolder) {
  const { value } = await ElMessageBox.prompt('子文件夹名称', `在 ${node.name} 下新建`).catch(() => ({ value: null as any }))
  if (!value) return
  await kbApi.createFolder({ parentId: node.id, name: value })
  loadTree()
}
async function renameFolder(node: KbFolder) {
  const { value } = await ElMessageBox.prompt('修改名称', '重命名', { inputValue: node.name }).catch(() => ({ value: null as any }))
  if (!value) return
  await kbApi.renameFolder(node.id, value)
  loadTree()
}
async function deleteFolder(node: KbFolder) {
  const ok = await ElMessageBox.confirm(`删除文件夹 “${node.name}” ？`, '提示', { type: 'warning' }).then(() => true).catch(() => false)
  if (!ok) return
  await kbApi.deleteFolder(node.id)
  loadTree()
}
async function addDataset(node: KbFolder) {
  const { value } = await ElMessageBox.prompt('知识库名称', '新建知识库').catch(() => ({ value: null as any }))
  if (!value) return
  await kbApi.createDataset({ folderId: node.id, name: value })
  ElMessage.success('知识库已创建')
  loadTree()
}
async function renameDataset(ds: KbDataset) {
  const { value } = await ElMessageBox.prompt('修改名称', '重命名', { inputValue: ds.name }).catch(() => ({ value: null as any }))
  if (!value) return
  await kbApi.renameDataset(ds.id, value)
  loadTree()
  if (activeDataset.value?.id === ds.id) activeDataset.value.name = value
}
async function deleteDataset(ds: KbDataset) {
  const ok = await ElMessageBox.confirm(`删除知识库 “${ds.name}” ？`, '提示', { type: 'warning' }).then(() => true).catch(() => false)
  if (!ok) return
  await kbApi.deleteDataset(ds.id)
  if (activeDataset.value?.id === ds.id) activeDataset.value = null
  loadTree()
}

async function openDataset(ds: KbDataset) {
  activeDataset.value = ds
  loadingFiles.value = true
  try {
    files.value = await kbApi.listFiles(ds.id)
  } finally {
    loadingFiles.value = false
  }
}

async function upload(opt: UploadRequestOptions) {
  if (!activeDataset.value) return
  const fd = new FormData()
  fd.append('file', opt.file as UploadRawFile)
  const res = await fetch(kbApi.uploadUrl(activeDataset.value.id), {
    method: 'POST',
    body: fd,
    headers: { Authorization: `Bearer ${auth.token}` }
  })
  const data = await res.json()
  if (data.code !== 0 && data.code !== 200) {
    ElMessage.error(data.msg || '上传失败')
    return
  }
  ElMessage.success('上传成功，开始向量化解析')
  openDataset(activeDataset.value)
}

async function deleteFile(f: KbFile) {
  const ok = await ElMessageBox.confirm(`删除文件 “${f.filename}” ？`, '提示', { type: 'warning' }).then(() => true).catch(() => false)
  if (!ok) return
  await kbApi.deleteFile(f.id)
  if (activeDataset.value) openDataset(activeDataset.value)
}

function fmtSize(n: number) {
  if (n < 1024) return n + ' B'
  if (n < 1024 * 1024) return (n / 1024).toFixed(1) + ' KB'
  if (n < 1024 * 1024 * 1024) return (n / 1024 / 1024).toFixed(1) + ' MB'
  return (n / 1024 / 1024 / 1024).toFixed(2) + ' GB'
}

const totalFiles = computed(() => files.value.length)
const totalSize = computed(() => files.value.reduce((a, b) => a + (b.size || 0), 0))

function toggleFolder(node: any) {
  node.expanded = !node.expanded
}
</script>

<template>
  <div class="kb-wrap">
    <aside class="tree-col">
      <div class="tree-head">
        <span>我的知识库</span>
        <el-button :icon="FolderAdd" text @click="addRootFolder">新建</el-button>
      </div>
      <el-tree
        :data="tree"
        :props="treeProps"
        node-key="id"
        default-expand-all
        class="kb-tree"
      >
        <template #default="{ node, data }">
          <div class="node-wrap">
            <div class="node">
              <el-button
                v-if="data.children?.length || data.datasets?.length"
                link
                class="expand-btn"
                @click.stop="toggleFolder(node)"
              >
                <el-icon><CaretBottom v-if="node.expanded" /><CaretRight v-else /></el-icon>
              </el-button>
              <span v-else class="expand-placeholder" />
              <el-icon v-if="data.children || data.datasets"><FolderOpened v-if="node.expanded" /><Folder v-else /></el-icon>
              <span class="label">{{ data.name }}</span>
              <div class="acts" @click.stop>
                <el-button link :icon="Plus" @click="addDataset(data)" title="新建知识库" />
                <el-button link :icon="FolderAdd" @click="addSubFolder(data)" title="新建子文件夹" />
                <el-button link :icon="EditPen" @click="renameFolder(data)" />
                <el-button link :icon="Delete" @click="deleteFolder(data)" />
              </div>
            </div>
            <div v-if="data.datasets?.length && node.expanded" class="ds-list">
              <div
                v-for="d in data.datasets"
                :key="d.id"
                class="ds-item"
                :class="{ active: activeDataset?.id === d.id }"
                @click.stop="openDataset(d)"
              >
                <el-icon><Document /></el-icon>
                <span class="t">{{ d.name }}</span>
                <div class="acts2" @click.stop>
                  <el-button link :icon="EditPen" @click="renameDataset(d)" />
                  <el-button link :icon="Delete" @click="deleteDataset(d)" />
                </div>
              </div>
            </div>
          </div>
        </template>
      </el-tree>
      <el-empty v-if="!tree.length" description="暂无数据" :image-size="80" />
    </aside>

    <main class="files-col">
      <template v-if="activeDataset">
        <header class="files-head">
          <div>
            <div class="title">{{ activeDataset.name }}</div>
            <div class="meta">{{ totalFiles }} 个文件 · {{ fmtSize(totalSize) }}</div>
          </div>
          <el-upload
            :show-file-list="false"
            :http-request="upload"
            multiple
          >
            <el-button type="primary" :icon="UploadFilled">上传文件</el-button>
          </el-upload>
        </header>
        <el-table :data="files" v-loading="loadingFiles" stripe>
          <el-table-column label="文件名" prop="filename" min-width="240">
            <template #default="{ row }">
              <el-icon class="f-ic"><Document /></el-icon>{{ row.filename }}
            </template>
          </el-table-column>
          <el-table-column label="类型" prop="mime" width="180" />
          <el-table-column label="大小" width="120">
            <template #default="{ row }">{{ fmtSize(row.size) }}</template>
          </el-table-column>
          <el-table-column label="上传时间" prop="createdAt" width="180" />
          <el-table-column label="操作" width="100" align="right">
            <template #default="{ row }">
              <el-button type="danger" link :icon="Delete" @click="deleteFile(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </template>
      <el-empty v-else description="请选择左侧一个知识库" />
    </main>
  </div>
</template>

<style lang="scss" scoped>
.kb-wrap {
  display: flex;
  height: 100%;
  background: #fff;
}
.tree-col {
  width: 320px;
  border-right: 1px solid #e5e7eb;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  .tree-head {
    padding: 14px 16px;
    display: flex;
    justify-content: space-between;
    align-items: center;
    border-bottom: 1px solid #f1f5f9;
    font-weight: 600;
    color: #1f2937;
  }
}
.kb-tree {
  flex: 1;
  overflow: auto;
  padding: 8px;
  :deep(.el-tree-node__content) {
    height: auto;
    padding: 4px 0;
    align-items: flex-start;
  }
  .node-wrap {
    width: 100%;
    display: flex;
    flex-direction: column;
  }
  .node {
    display: flex;
    align-items: center;
    gap: 6px;
    flex: 1;
    font-size: 14px;
    &:hover .acts {
      visibility: visible;
    }
    .label {
      flex: 1;
      white-space: nowrap;
      overflow: hidden;
      text-overflow: ellipsis;
    }
    .acts {
      visibility: hidden;
      display: flex;
      gap: 2px;
    }
    .expand-btn {
      width: 18px;
      height: 18px;
      color: #64748b;
      margin-right: 0;
    }
    .expand-placeholder {
      width: 18px;
      display: inline-block;
    }
  }
}
.ds-list {
  padding-left: 22px;
}
.ds-item {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 6px 8px;
  border-radius: 6px;
  cursor: pointer;
  font-size: 13px;
  color: #4b5563;
  &:hover {
    background: #f3f4f6;
    .acts2 {
      visibility: visible;
    }
  }
  &.active {
    background: #eef2ff;
    color: #4338ca;
  }
  .t {
    flex: 1;
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }
  .cnt {
    font-size: 12px;
    color: #9ca3af;
  }
  .acts2 {
    visibility: hidden;
    display: flex;
    gap: 2px;
  }
}
.files-col {
  flex: 1;
  padding: 16px 24px;
  overflow: auto;
}
.files-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding-bottom: 14px;
  margin-bottom: 14px;
  border-bottom: 1px solid #e5e7eb;
  .title {
    font-size: 16px;
    font-weight: 600;
    color: #1f2937;
  }
  .meta {
    margin-top: 4px;
    font-size: 12px;
    color: #6b7280;
  }
}
.f-ic {
  margin-right: 4px;
  color: #6366f1;
}
</style>
