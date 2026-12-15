<script setup>
import { computed, onUnmounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { verifyImage } from '../api'

const fileList = ref([])
const previewUrl = ref('')
const verifying = ref(false)
const result = ref(null)

const level = computed(() => {
  if (!result.value) return ''
  if (result.value.matchType === 'EXACT') return 'success'
  if (result.value.matchType === 'VISUAL') return 'warning'
  return 'danger'
})

const resultTitle = computed(() => {
  if (!result.value) return ''
  if (result.value.matchType === 'EXACT') return '确权有效'
  if (result.value.matchType === 'VISUAL') return '视觉一致'
  return '未查询到登记记录'
})

const matchLabel = computed(() => {
  if (!result.value) return ''
  if (result.value.matchType === 'EXACT') return '字节指纹一致'
  if (result.value.matchType === 'VISUAL') return '视觉指纹一致（文件不同）'
  return '未匹配'
})

const handleFileChange = (uploadFile) => {
  fileList.value = [uploadFile]
  if (previewUrl.value) {
    URL.revokeObjectURL(previewUrl.value)
  }
  previewUrl.value = URL.createObjectURL(uploadFile.raw)
  result.value = null
}

const handleExceed = () => {
  ElMessage.warning('一次仅支持验证一张图片，请先移除已选图片')
}

const handleRemove = () => {
  if (previewUrl.value) {
    URL.revokeObjectURL(previewUrl.value)
  }
  previewUrl.value = ''
  result.value = null
}

const handleVerify = async () => {
  const raw = fileList.value[0]?.raw
  if (!raw) {
    ElMessage.warning('请先选择待验证图片')
    return
  }
  verifying.value = true
  try {
    result.value = await verifyImage(raw)
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    verifying.value = false
  }
}

const formatTime = (value) => (value ? value.replace('T', ' ').slice(0, 19) : '-')

onUnmounted(() => {
  if (previewUrl.value) {
    URL.revokeObjectURL(previewUrl.value)
  }
})
</script>

<template>
  <section>
    <div class="page-head">
      <div>
        <h2>图片验真</h2>
        <p>
          上传一张作品图片，系统先按 SHA-256 做字节级比对；若文件被压缩、缩放或转换过，
          再用感知哈希判断是否同一幅画面。字节一致为「确权有效」，画面一致为「视觉一致」。
        </p>
      </div>
    </div>

    <div class="verify-grid">
      <div class="panel">
        <el-upload
          v-model:file-list="fileList"
          drag
          :auto-upload="false"
          :limit="1"
          accept="image/*"
          :on-change="handleFileChange"
          :on-remove="handleRemove"
          :on-exceed="handleExceed"
        >
          <div class="upload-hint">
            <div class="upload-title">拖拽作品图片到此处</div>
            <div class="upload-sub">或点击选择，支持 JPG / PNG</div>
          </div>
        </el-upload>

        <div v-if="previewUrl" class="preview-wrap">
          <img :src="previewUrl" class="verify-preview" alt="待验证图片" />
        </div>

        <el-button
          type="primary"
          size="large"
          class="verify-button"
          :loading="verifying"
          @click="handleVerify"
        >
          开始验真
        </el-button>

        <div class="tip">
          提示：验真对象是“文件字节”而非画面内容。请上传当初登记的原始文件；
          用聊天软件转发、截图或另存后的图片，指纹会不同，这是正常的存证特性。
        </div>
      </div>

      <div v-if="!result" class="panel empty-result">
        <div class="empty-mark">?</div>
        <h3>等待验证</h3>
        <p>上传图片后，这里会显示指纹匹配结果、链上登记信息与交易凭证。</p>
      </div>

      <div v-else class="result-card" :class="level">
        <div class="result-title">
          <span class="result-icon">{{ result.matchType === 'EXACT' ? '✓' : result.matchType === 'VISUAL' ? '≈' : '×' }}</span>
          {{ resultTitle }}
        </div>
        <div class="result-message">{{ result.message }}</div>

        <div class="kv">
          <span class="k">图片指纹</span>
          <span class="v mono">{{ result.fileHash }}</span>
          <span class="k">匹配方式</span>
          <span class="v">{{ matchLabel }}</span>
          <span class="k">相似度</span>
          <span class="v">{{ result.similarity }}%</span>
          <span class="k">链节点</span>
          <span class="v">{{ result.chainAvailable ? '已连接' : '未连接' }}</span>
          <template v-if="result.work">
            <span class="k">作品</span>
            <span class="v">《{{ result.work.title }}》 {{ result.work.code }}</span>
            <span class="k">创作者</span>
            <span class="v">{{ result.work.creator }}</span>
            <span class="k">资产编号</span>
            <span class="v mono">{{ result.work.assetId }}</span>
            <span class="k">交易哈希</span>
            <span class="v mono">{{ result.work.txHash || '-' }}</span>
            <span class="k">区块高度</span>
            <span class="v">{{ result.work.blockNumber ?? '-' }}</span>
            <span class="k">上链时间</span>
            <span class="v">{{ formatTime(result.work.registeredAt) }}</span>
          </template>
        </div>
      </div>
    </div>
  </section>
</template>

<style scoped>
.upload-hint {
  padding: 28px 0;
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

.preview-wrap {
  margin: 18px 0;
}

.verify-button {
  width: 100%;
}

.empty-result {
  min-height: 300px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-align: center;
  gap: 8px;
}

.empty-mark {
  width: 56px;
  height: 56px;
  border-radius: 50%;
  border: 1px dashed var(--line);
  display: grid;
  place-items: center;
  font-family: "Songti SC", serif;
  font-size: 26px;
  color: var(--ink-soft);
}

.empty-result h3 {
  font-size: 20px;
}

.empty-result p {
  margin: 0;
  max-width: 340px;
  color: var(--ink-soft);
  font-size: 13px;
  line-height: 1.8;
}

.result-icon {
  width: 30px;
  height: 30px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  font-size: 17px;
  color: #fff;
  background: #3f8f5f;
}

.result-card.warning .result-icon {
  background: #c08a2c;
}

.result-card.danger .result-icon {
  background: #b4453c;
}
</style>
