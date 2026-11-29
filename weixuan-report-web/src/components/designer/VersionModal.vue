<template>
  <div class="vm-mask" @click.self="$emit('close')">
    <div class="vm-dialog">
      <div class="vm-head">
        <b>版本历史 · {{ displayName }}</b>
        <button class="vm-close" @click="$emit('close')">×</button>
      </div>
      <div class="vm-body">
        <div v-if="loading" class="vm-state">加载中…</div>
        <div v-else-if="error" class="vm-state vm-error">{{ error }}</div>
        <div v-else class="vm-layout">
          <div class="vm-list">
            <div v-for="v in versions" :key="v.id" class="vm-item" :class="{ active: selected?.version === v.version }"
                 @click="select(v)">
              <span class="vm-ver">v{{ v.version }}</span>
              <span class="vm-note">{{ v.changeNote || '保存报表' }}</span>
              <span class="vm-by">{{ v.createdBy || 'system' }}</span>
              <span class="vm-time">{{ v.createdAt }}</span>
            </div>
            <div v-if="!versions.length" class="vm-state">暂无历史版本</div>
          </div>
          <div class="vm-preview">
            <div v-if="!selected" class="vm-state">选择一个版本查看内容</div>
            <template v-else>
              <div class="vm-preview-bar">
                <span>版本 v{{ selected.version }} · {{ selected.createdAt }}</span>
                <button class="hp-btn primary small" @click="rollback" :disabled="rolling">
                  {{ rolling ? '回滚中…' : '↶ 回滚到此版本' }}
                </button>
              </div>
              <pre class="vm-xml">{{ content || '加载中…' }}</pre>
            </template>
          </div>
        </div>
      </div>
    </div>
    <div v-if="toast" class="toast">{{ toast }}</div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { api } from '../../api'

const props = defineProps({
  file: { type: String, required: true }   // 形如 db:报表名.weixuan.xml
})
const emit = defineEmits(['close', 'rolled'])

const reportName = computed(() => props.file.replace(/^(db|file):/, ''))
const displayName = computed(() => reportName.value.replace(/\.weixuan\.xml$/i, ''))
const versions = ref([])
const selected = ref(null)
const content = ref('')
const loading = ref(true), rolling = ref(false)
const error = ref(''), toast = ref('')
let timer
function notify(m) { toast.value = m; clearTimeout(timer); timer = setTimeout(() => toast.value = '', 3000) }

async function load() {
  loading.value = true; error.value = ''
  try {
    const r = await api.adminVersions(reportName.value)
    versions.value = r.data || []
    if (versions.value.length) await select(versions.value[0])
  } catch (e) { error.value = '加载失败：' + (e.response?.data?.message || e.message) }
  finally { loading.value = false }
}
async function select(v) {
  selected.value = v; content.value = ''
  try { content.value = (await api.adminVersionContent(reportName.value, v.version)).data || '' }
  catch (e) { content.value = '加载失败：' + e.message }
}
async function rollback() {
  if (!selected.value) return
  if (!confirm('确定回滚到 v' + selected.value.version + '？当前内容会被覆盖，但会作为新版本保留。')) return
  rolling.value = true
  try {
    const r = await api.adminRollback(reportName.value, selected.value.version)
    if (r.data?.success) { notify('✓ 已回滚到 v' + selected.value.version); emit('rolled'); await load() }
    else notify('回滚失败')
  } catch (e) { notify('回滚失败：' + e.message) }
  finally { rolling.value = false }
}
onMounted(load)
</script>
