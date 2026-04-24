import http from './http'

export interface KbFolder {
  id: number
  parentId: number | null
  name: string
  children?: KbFolder[]
  datasets?: KbDataset[]
}
export interface KbDataset {
  id: number
  folderId: number
  name: string
  description?: string
  folderName?: string
  fileCount?: number
}
export interface KbFile {
  id: number
  datasetId: number
  filename: string
  size: number
  mime: string
  createdAt: string
}

export const kbApi = {
  tree: () => http.get<any, KbFolder[]>('/kb/folders/tree'),
  createFolder: (data: { parentId: number | null; name: string }) =>
    http.post<any, KbFolder>('/kb/folders', data),
  renameFolder: (id: number, name: string) =>
    http.put(`/kb/folders/${id}`, { name }),
  deleteFolder: (id: number) => http.delete(`/kb/folders/${id}`),

  createDataset: (data: { folderId: number; name: string }) =>
    http.post<any, KbDataset>('/kb/datasets', data),
  renameDataset: (id: number, name: string) =>
    http.put(`/kb/datasets/${id}`, { name }),
  deleteDataset: (id: number) => http.delete(`/kb/datasets/${id}`),
  listDatasets: (folderId?: number) =>
    http.get<any, KbDataset[]>('/kb/datasets', { params: { folderId: folderId ?? 0 } }),
  listMyDatasets: (keyword?: string) =>
    http.get<any, KbDataset[]>('/kb/datasets/mine', { params: { keyword } }),

  listFiles: (datasetId: number) =>
    http.get<any, KbFile[]>('/kb/files', { params: { datasetId } }),
  deleteFile: (id: number) => http.delete(`/kb/files/${id}`),
  uploadUrl: (datasetId: number) =>
    `${import.meta.env.VITE_API_BASE}/kb/files/upload?datasetId=${datasetId}`
}
