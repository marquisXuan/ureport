<template>
  <div class="mgmt-page">
    <div class="page-heading">
      <h1>预置模板</h1>
      <p>从模板快速创建报表，模板由系统内置或标记为预置的报表提供</p>
    </div>

    <div class="mgmt-body">
      <div class="tpl-grid">
        <!-- 空白模板 -->
        <div class="tpl-card">
          <div class="tpl-thumb blank-thumb">
            <svg viewBox="0 0 48 56" class="tpl-icon"><rect x="6" y="4" width="36" height="48" rx="3" fill="#fff" stroke="#cbd5e1" stroke-width="2"/><path d="M14 16h20M14 24h20M14 32h20M14 40h12" stroke="#94a3b8" stroke-width="2" stroke-linecap="round"/></svg>
          </div>
          <div class="tpl-info">
            <h3>空白报表</h3>
            <p>从一张空白网格开始设计</p>
            <button class="hp-btn primary" @click="useBlank">使用模板</button>
          </div>
        </div>

        <!-- 系统内置模板 -->
        <div class="tpl-card" v-for="t in builtinTemplates" :key="t.file">
          <div class="tpl-thumb">
            <svg viewBox="0 0 48 56" class="tpl-icon">
              <path fill="#2563eb" d="M4 2h26l14 14v38a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2z"/>
              <path fill="#1d4ed8" d="M30 2l14 14H30z"/>
              <rect x="8" y="22" width="32" height="4" rx="1" fill="#fff" opacity=".9"/>
              <rect x="8" y="30" width="24" height="3" rx="1" fill="#fff" opacity=".7"/>
              <rect x="8" y="36" width="28" height="3" rx="1" fill="#fff" opacity=".7"/>
              <rect x="8" y="42" width="20" height="3" rx="1" fill="#fff" opacity=".7"/>
            </svg>
            <span class="tpl-tag">内置</span>
          </div>
          <div class="tpl-info">
            <h3>{{ t.name }}</h3>
            <p>{{ t.desc }}</p>
            <button class="hp-btn primary" @click="useTemplate(t)">使用模板</button>
          </div>
        </div>

        <!-- 用户预置报表 -->
        <div class="tpl-card" v-for="t in presets" :key="t.file">
          <div class="tpl-thumb">
            <svg viewBox="0 0 48 56" class="tpl-icon">
              <path fill="#2563eb" d="M4 2h26l14 14v38a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2z"/>
              <path fill="#1d4ed8" d="M30 2l14 14H30z"/>
              <rect x="9" y="24" width="30" height="3" rx="1" fill="#fff" opacity=".85"/>
              <rect x="9" y="31" width="22" height="3" rx="1" fill="#fff" opacity=".7"/>
              <rect x="9" y="38" width="26" height="3" rx="1" fill="#fff" opacity=".7"/>
            </svg>
            <span class="tpl-tag gold">{{ t.reportType === 'builtin' ? '内置' : '预置' }}</span>
          </div>
          <div class="tpl-info">
            <h3>{{ t.name }}</h3>
            <p>{{ t.providerName }}</p>
            <button class="hp-btn primary" @click="useTemplate(t)">使用模板</button>
          </div>
        </div>
      </div>

      <div class="tpl-hint">
        <b>说明：</b>点击模板会以该模板为基础打开设计器，编辑后请使用「另存为」保存为新报表，避免覆盖模板本身。
      </div>
    </div>

    <div v-if="toast" class="toast">{{ toast }}</div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { api } from '../api'

const router = useRouter()
const presets = ref([])
const toast = ref('')

const BUILTIN_FILE = 'classpath:template/template.weixuan.xml'
const builtinTemplates = [
  { file: BUILTIN_FILE, name: '示例报表模板', desc: '系统内置的标准报表模板', content: null }
]

async function loadAll() {
  try {
    const resp = await api.loadReportProviders()
    const list = []
    const providers = Array.isArray(resp.data) ? resp.data : []
    for (const p of providers) {
      const prefix = p.prefix || ''
      for (const f of (p.reportFiles || [])) {
        if (f.name.startsWith('_')) continue
        // 只显示预置(preset)和内置(builtin)类型；自定义报表不出现在预置模板页
        if (f.reportType !== 'preset' && f.reportType !== 'builtin') continue
        const full = prefix + f.name
        list.push({ file: full, name: f.name.replace(/\.weixuan\.xml$/i, ''), providerName: p.name || prefix, reportType: f.reportType })
      }
    }
    presets.value = list
  } catch (e) { notify('加载模板失败：' + (e.message || e)) }
}

function useBlank() {
  router.push({ path: '/designer', query: { new: '1' } })
}
function useTemplate(t) {
  const query = new URLSearchParams({ _u: t.file, fromTemplate: '1', name: t.name })
  window.open(`${location.origin}/designer?${query.toString()}`, '_blank')
}

let toastTimer = null
function notify(msg) {
  toast.value = msg
  clearTimeout(toastTimer)
  toastTimer = setTimeout(() => { toast.value = '' }, 3200)
}

onMounted(loadAll)
</script>
