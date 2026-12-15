<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { fetchWorks, importDocx, registerAllWorks, registerWork } from '../api'

const works = ref([])
const fileList = ref([])
const loading = ref(false)
const importing = ref(false)
const registeringAll = ref(false)
const detailVisible = ref(false)
const activeWork = ref(null)

const total = computed(() => works.value.length)
const onChainCount = computed(() => works.value.filter((item) => item.status === 'ON_CHAIN').length)
const pendingCount = computed(() => total.value - onChainCount.value)

const load = async () => {
  loading.value = true
  try {
    works.value = await fetchWorks()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    loading.value = false
  }
}

const handleExceed = () => {
  ElMessage.warning('一次仅支持导入一个 .docx 文档，请先移除已选文件')
}

const handleImport = async () => {
  const raw = fileList.value[0]?.raw
  if (!raw) {
    ElMessage.warning('请先选择确权 .docx 文档')
    return
  }
  importing.value = true
  try {
    const result = await importDocx(raw)
    const extra = result.skipped ? `，跳过已上链 ${result.skipped} 件` : ''
    ElMessage.success(`解析完成：共 ${result.total} 件，新增 ${result.created}，更新 ${result.updated}${extra}`)
    fileList.value = []
    works.value = result.works
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    importing.value = false
  }
}

const handleRegister = async (work) => {
  try {
    const result = await registerWork(work.id)
    if (result.success) {
      ElMessage.success(`《${work.title}》${result.message}`)
      await load()
    } else {
      ElMessage.error(result.message)
    }
  } catch (error) {
    ElMessage.error(error.message)
  }
}

const handleRegisterAll = async () => {
  if (!pendingCount.value) {
    ElMessage.info('当前没有待上链作品')
    return
  }
  try {
    await ElMessageBox.confirm(
      `将对 ${pendingCount.value} 件待上链作品逐条写入区块链，确认继续？`,
      '批量上链',
      { type: 'warning', confirmButtonText: '开始上链', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  registeringAll.value = true
  try {
    const result = await registerAllWorks()
    if (result.failed === 0) {
      ElMessage.success(`批量上链完成：成功 ${result.success} 件`)
    } else {
      ElMessage.warning(`批量上链完成：成功 ${result.success} 件，失败 ${result.failed} 件`)
    }
    await load()
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    registeringAll.value = false
  }
}

const openDetail = (work) => {
  activeWork.value = work
  detailVisible.value = true
}

const copy = async (text) => {
  if (!text) return
  try {
    await navigator.clipboard.writeText(text)
    ElMessage.success('已复制')
  } catch {
    ElMessage.warning('复制失败，请手动选择文本')
  }
}

const shortHash = (hash) => (hash ? `${hash.slice(0, 10)}…${hash.slice(-6)}` : '-')
const formatTime = (value) => (value ? value.replace('T', ' ').slice(0, 19) : '-')

onMounted(load)
</script>

<template>
  <section>
    <div class="page-head">
      <div>
        <h2>作品登记</h2>
        <p>
          上传确权文档后，系统按“作品信息 + 图片”的顺序解析每件作品，计算图片 SHA-256 指纹与元数据摘要，
          再将指纹写入本地区块链，形成不可篡改的确权记录。
        </p>
      </div>
    </div>

    <div class="panel upload-panel">
      <el-upload
        v-model:file-list="fileList"
        drag
        :auto-upload="false"
        :limit="1"
        accept=".docx"
        :on-exceed="handleExceed"
      >
        <div class="upload-hint">
          <div class="upload-title">将 .docx 确权文档拖到此处</div>
          <div class="upload-sub">或点击选择文件，支持 40 件作品批量解析</div>
        </div>
      </el-upload>

      <div class="upload-side">
        <div>
          <h3>处理流程</h3>
          <ol>
            <li>解析文档段落，识别作品名称、创作者、尺寸、材质与创作时间</li>
            <li>提取每件作品对应图片，计算 SHA-256 图片指纹</li>
            <li>生成元数据摘要与资产编号，写入本地链</li>
            <li>验真时重新计算指纹，与链上记录逐字节比对</li>
          </ol>
        </div>
        <div class="upload-actions">
          <el-button type="primary" size="large" :loading="importing" @click="handleImport">解析并导入</el-button>
          <el-button size="large" @click="load">刷新列表</el-button>
        </div>
      </div>
    </div>

    <div class="stats">
      <div class="stat-card">
        <div class="label">作品总数</div>
        <div class="value">{{ total }}</div>
      </div>
      <div class="stat-card accent">
        <div class="label">已上链</div>
        <div class="value">{{ onChainCount }}</div>
      </div>
      <div class="stat-card">
        <div class="label">待上链</div>
        <div class="value">{{ pendingCount }}</div>
      </div>
    </div>

    <div class="toolbar">
      <h3>作品清单</h3>
      <div class="toolbar-actions">
        <el-button :loading="loading" @click="load">刷新</el-button>
        <el-button type="primary" :loading="registeringAll" :disabled="!pendingCount" @click="handleRegisterAll">
          全部上链
        </el-button>
      </div>
    </div>

    <div class="panel">
      <el-table v-loading="loading" :data="works" row-key="id" stripe>
        <el-table-column label="封面" width="96">
          <template #default="{ row }">
            <el-image
              v-if="row.imageUrl"
              :src="row.imageUrl"
              fit="cover"
              class="table-cover"
              :preview-src-list="[row.imageUrl]"
              preview-teleported
            />
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column prop="code" label="编号" width="90" />
        <el-table-column label="作品名称" min-width="200">
          <template #default="{ row }">
            <div class="work-title">《{{ row.title }}》</div>
            <div class="work-sub">{{ row.dimension }} · {{ row.material }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="creator" label="创作者" width="110" />
        <el-table-column prop="createdDate" label="创作时间" width="120" />
        <el-table-column label="图片指纹" min-width="230">
          <template #default="{ row }">
            <button class="hash-chip" :title="row.fileHash" @click="copy(row.fileHash)">
              {{ shortHash(row.fileHash) }}
            </button>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === 'ON_CHAIN' ? 'success' : 'warning'" effect="light">
              {{ row.status === 'ON_CHAIN' ? '已上链' : '待上链' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
            <el-button
              v-if="row.status !== 'ON_CHAIN'"
              link
              type="danger"
              @click="handleRegister(row)"
            >
              上链
            </el-button>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="暂无作品，请先导入确权文档" />
        </template>
      </el-table>
    </div>

    <el-dialog v-model="detailVisible" title="确权详情" width="780px">
      <div v-if="activeWork" class="detail-grid">
        <div>
          <el-image
            v-if="activeWork.imageUrl"
            :src="activeWork.imageUrl"
            fit="contain"
            class="detail-cover"
            :preview-src-list="[activeWork.imageUrl]"
            preview-teleported
          />
        </div>
        <el-descriptions :column="1" border>
          <el-descriptions-item label="作品编号">{{ activeWork.code }}</el-descriptions-item>
          <el-descriptions-item label="作品名称">《{{ activeWork.title }}》</el-descriptions-item>
          <el-descriptions-item label="创作者">{{ activeWork.creator }}</el-descriptions-item>
          <el-descriptions-item label="尺寸">{{ activeWork.dimension }}</el-descriptions-item>
          <el-descriptions-item label="材质">{{ activeWork.material }}</el-descriptions-item>
          <el-descriptions-item label="创作时间">{{ activeWork.createdDate }}</el-descriptions-item>
          <el-descriptions-item label="图片指纹">
            <span class="mono">{{ activeWork.fileHash }}</span>
            <el-button link type="primary" @click="copy(activeWork.fileHash)">复制</el-button>
          </el-descriptions-item>
          <el-descriptions-item label="资产编号">
            <span class="mono">{{ activeWork.assetId }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="元数据摘要">
            <span class="mono">{{ activeWork.metaHash }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag :type="activeWork.status === 'ON_CHAIN' ? 'success' : 'warning'" effect="light">
              {{ activeWork.status === 'ON_CHAIN' ? '已上链' : '待上链' }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="交易哈希">
            <span class="mono">{{ activeWork.txHash || '-' }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="区块高度">{{ activeWork.blockNumber ?? '-' }}</el-descriptions-item>
          <el-descriptions-item label="上链时间">{{ formatTime(activeWork.registeredAt) }}</el-descriptions-item>
        </el-descriptions>
      </div>
    </el-dialog>
  </section>
</template>

<style scoped>
.upload-hint {
  padding: 32px 0;
}

.upload-title {
  font-size: 17px;
  font-weight: 600;
  margin-bottom: 8px;
}

.upload-sub {
  font-size: 13px;
  color: var(--ink-soft);
}

.table-cover {
  width: 62px;
  height: 62px;
  border-radius: 8px;
  border: 1px solid var(--line);
}
</style>
