<template>
  <!-- 打开报表对话框 -->
  <div v-if="dialog === 'open'" class="modal-overlay" @click.self="close">
    <div class="modal">
      <div class="modal-header"><h3>打开报表</h3><button class="modal-close" @click="close">×</button></div>
      <div class="modal-body">
        <div class="prop-field">
          <label>报表提供者</label>
          <select v-model="providerPrefix" @change="loadFiles">
            <option v-for="p in providers" :key="p.prefix" :value="p.prefix">{{ p.name }}</option>
          </select>
        </div>
        <div class="file-list">
          <div v-if="!currentFiles.length" class="empty-hint">该提供者下暂无报表文件</div>
          <div v-for="f in currentFiles" :key="f.name" class="file-item" @dblclick="doOpen(f.name)">
            <span>📄 {{ f.name }}</span>
            <span class="file-date">{{ f.updateDate }}</span>
            <span class="file-actions">
              <button @click.stop="doOpen(f.name)">打开</button>
              <button class="danger" @click.stop="doDelete(f.name)">删除</button>
            </span>
          </div>
        </div>
      </div>
    </div>
  </div>

  <!-- 保存对话框 -->
  <div v-if="dialog === 'saveAs'" class="modal-overlay" @click.self="close">
    <div class="modal small">
      <div class="modal-header"><h3>另存为</h3><button class="modal-close" @click="close">×</button></div>
      <div class="modal-body">
        <div class="prop-field">
          <label>报表提供者</label>
          <select v-model="providerPrefix">
            <option v-for="p in providers" :key="p.prefix" :value="p.prefix">{{ p.name }}</option>
          </select>
        </div>
        <div class="prop-field">
          <label>文件名（不含扩展名）</label>
          <input v-model="saveFileName" placeholder="如 myReport" @keyup.enter="doSaveAs" />
        </div>
      </div>
      <div class="modal-footer">
        <button class="btn" @click="close">取消</button>
        <button class="btn primary" @click="doSaveAs">保存</button>
      </div>
    </div>
  </div>

  <!-- 报表设置对话框 -->
  <div v-if="dialog === 'settings'" class="modal-overlay" @click.self="close">
    <div class="modal wide">
      <div class="modal-header"><h3>报表设置</h3><button class="modal-close" @click="close">×</button></div>
      <div class="modal-body settings-body">
        <div class="settings-grid">
          <div class="prop-field">
            <label>纸张类型</label>
            <select v-model="paper.paperType">
              <option v-for="p in paperTypes" :key="p" :value="p">{{ p }}</option>
            </select>
          </div>
          <div class="prop-field">
            <label>方向</label>
            <select v-model="paper.orientation">
              <option value="portrait">纵向</option>
              <option value="landscape">横向</option>
            </select>
          </div>
          <div class="prop-field"><label>左边距(mm)</label><input type="number" :value="pointToMm(paper.leftMargin)" @input="paper.leftMargin = mmToPoint(+$event.target.value)" /></div>
          <div class="prop-field"><label>右边距(mm)</label><input type="number" :value="pointToMm(paper.rightMargin)" @input="paper.rightMargin = mmToPoint(+$event.target.value)" /></div>
          <div class="prop-field"><label>上边距(mm)</label><input type="number" :value="pointToMm(paper.topMargin)" @input="paper.topMargin = mmToPoint(+$event.target.value)" /></div>
          <div class="prop-field"><label>下边距(mm)</label><input type="number" :value="pointToMm(paper.bottomMargin)" @input="paper.bottomMargin = mmToPoint(+$event.target.value)" /></div>
          <div class="prop-field">
            <label>分页模式</label>
            <select v-model="paper.pagingMode">
              <option value="fitpage">按页适配</option>
              <option value="fixrows">固定行数</option>
            </select>
          </div>
          <div class="prop-field" v-if="paper.pagingMode === 'fixrows'"><label>固定行数</label><input type="number" v-model.number="paper.fixRows" /></div>
        </div>
        <div class="settings-section">
          <h4>页眉页脚</h4>
          <div class="settings-grid">
            <div class="prop-field"><label>页眉左</label><input v-model="header.left" /></div>
            <div class="prop-field"><label>页眉中</label><input v-model="header.center" /></div>
            <div class="prop-field"><label>页眉右</label><input v-model="header.right" /></div>
            <div class="prop-field"><label>页脚左</label><input v-model="footer.left" /></div>
            <div class="prop-field"><label>页脚中</label><input v-model="footer.center" /></div>
            <div class="prop-field"><label>页脚右</label><input v-model="footer.right" /></div>
          </div>
        </div>
      </div>
      <div class="modal-footer">
        <button class="btn" @click="close">取消</button>
        <button class="btn primary" @click="applySettings">应用</button>
      </div>
    </div>
  </div>

  <!-- 尺寸输入对话框 -->
  <div v-if="dialog === 'size'" class="modal-overlay" @click.self="close">
    <div class="modal tiny">
      <div class="modal-header"><h3>{{ sizeTarget === 'row' ? '设置行高' : '设置列宽' }}</h3><button class="modal-close" @click="close">×</button></div>
      <div class="modal-body">
        <div class="prop-field">
          <label>像素值 (px)</label>
          <input type="number" v-model.number="sizeValue" @keyup.enter="applySize" />
        </div>
      </div>
      <div class="modal-footer">
        <button class="btn" @click="close">取消</button>
        <button class="btn primary" @click="applySize">确定</button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, watch } from 'vue'
import { useReportStore } from '../../stores/report'
import { api } from '../../api'
import { mmToPoint } from '../../utils/reportModel'

const props = defineProps({ dialog: String, sizeInfo: Object })
const emit = defineEmits(['close', 'opened', 'saved', 'notify'])
const store = useReportStore()

const providers = ref([])
const providerPrefix = ref('')
const currentFiles = ref([])
const saveFileName = ref('')
const paper = ref({})
const header = ref({})
const footer = ref({})
const sizeTarget = ref('row')
const sizeIndex = ref(0)
const sizeValue = ref(20)
const paperTypes = ['A4', 'A3', 'A5', 'B4', 'B5', 'LETTER', 'CUSTOM']

const pointToMm = (pt) => Math.round((pt || 0) / 2.834646 * 10) / 10
const close = () => emit('close')

watch(() => props.dialog, async (d) => {
  if (d === 'open' || d === 'saveAs') {
    try {
      const resp = await api.loadReportProviders()
      providers.value = resp.data || []
      if (providers.value.length && !providerPrefix.value) {
        providerPrefix.value = providers.value[0].prefix || ''
      }
      loadFiles()
    } catch (e) { emit('notify', '加载提供者失败: ' + e.message) }
  }
  if (d === 'settings') {
    paper.value = Object.assign({}, store.report.paper)
    header.value = Object.assign({}, store.report.header || {})
    footer.value = Object.assign({}, store.report.footer || {})
  }
  if (d === 'size' && props.sizeInfo) {
    sizeTarget.value = props.sizeInfo.type
    sizeIndex.value = props.sizeInfo.index
    sizeValue.value = props.sizeInfo.type === 'row'
      ? (store.report.rows[props.sizeInfo.index]?.height || 18)
      : (store.report.columns[props.sizeInfo.index]?.width || 80)
  }
})

async function loadFiles() {
  const p = providers.value.find((x) => (x.prefix || '') === providerPrefix.value)
  currentFiles.value = p?.reportFiles || []
}

function doOpen(fileName) {
  const full = providerPrefix.value + fileName
  emit('opened', full)
  close()
}
async function doDelete(fileName) {
  const full = providerPrefix.value + fileName
  if (!confirm('确定删除报表 ' + full + ' ?')) return
  try {
    await api.deleteReportFile(full)
    emit('notify', '已删除')
    loadFiles()
  } catch (e) { emit('notify', '删除失败: ' + e.message) }
}
function doSaveAs() {
  if (!saveFileName.value.trim()) { emit('notify', '请输入文件名'); return }
  const full = providerPrefix.value + saveFileName.value.trim() + '.weixuan.xml'
  emit('saved', full)
  close()
}
function applySettings() {
  store.report.paper = Object.assign({}, paper.value)
  store.report.header = Object.assign({}, header.value)
  store.report.footer = Object.assign({}, footer.value)
  store.dirty = true
  emit('notify', '设置已应用')
  close()
}
function applySize() {
  if (sizeTarget.value === 'row') store.setRowHeight(sizeIndex.value, sizeValue.value)
  else store.setColWidth(sizeIndex.value, sizeValue.value)
  close()
}
</script>
