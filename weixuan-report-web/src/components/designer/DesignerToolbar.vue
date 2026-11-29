<template>
  <div class="ribbon">
    <!-- 页签 -->
    <div class="ribbon-tabs">
      <div class="ribbon-tab-list">
        <button v-for="t in tabs" :key="t.key" :class="{ active: activeTab === t.key }" @click="activeTab = t.key">{{ t.label }}</button>
      </div>
      <span class="ribbon-hint" v-if="store.selected">已选 {{ cellDisplayName }}</span>
    </div>

    <!-- ===== 开始 ===== -->
    <div v-if="activeTab === 'home'" class="ribbon-body">
      <!-- 文件操作（最前） -->
      <div class="rb-group">
        <div class="rb-group-inner">
          <button class="rb-big" @click="act('new')" title="新建报表 (Ctrl+N)">
            <svg viewBox="0 0 24 24"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><path d="M14 2v6h6"/></svg>
            <span>新建</span>
          </button>
          <button class="rb-big" @click="act('open')" title="打开报表">
            <svg viewBox="0 0 24 24"><path d="M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"/></svg>
            <span>打开</span>
          </button>
          <button class="rb-big" @click="act('save')" :disabled="!store.fileName" title="保存 (Ctrl+S)" style="position:relative">
            <svg viewBox="0 0 24 24"><path d="M19 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11l5 5v11a2 2 0 0 1-2 2z"/><path d="M17 21v-8H7v8M7 3v5h8"/></svg>
            <span>保存</span><i v-if="store.dirty" class="dirty-dot"></i>
          </button>
          <button class="rb-big" @click="act('saveAs')" title="另存为">
            <svg viewBox="0 0 24 24"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><path d="M14 2v6h6M9 15h6M12 12v6"/></svg>
            <span>另存为</span>
          </button>
          <button class="rb-big rb-preview" @click="act('preview')" title="预览报表">
            <svg viewBox="0 0 24 24"><path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7-10-7-10-7z"/><circle cx="12" cy="12" r="3"/></svg>
            <span>预览</span>
          </button>
        </div>
        <div class="rb-group-label">文件</div>
      </div>

      <!-- 剪贴板 -->
      <div class="rb-group">
        <div class="rb-group-inner">
          <button class="rb-big" @click="act('copy')" title="复制 (Ctrl+C)">
            <svg viewBox="0 0 24 24"><rect x="8" y="8" width="12" height="12" rx="1.5"/><path d="M16 8V5a2 2 0 0 0-2-2H5a2 2 0 0 0-2 2v9a2 2 0 0 0 2 2h3"/></svg>
            <span>复制</span>
          </button>
          <button class="rb-big" @click="act('paste')" title="粘贴 (Ctrl+V)">
            <svg viewBox="0 0 24 24"><path d="M6 3h12a1 1 0 0 1 1 1v3H5V4a1 1 0 0 1 1-1z"/><path d="M5 7h14v13a1 1 0 0 1-1 1H6a1 1 0 0 1-1-1z"/></svg>
            <span>粘贴</span>
          </button>
          <button class="rb-mini" @click="act('formatPainter')" title="格式刷">
            <svg viewBox="0 0 24 24"><path d="M4 4h10v4H4zM7 8v4l8 8 3-3-8-8H7z"/></svg>
          </button>
        </div>
        <div class="rb-group-label">剪贴板</div>
      </div>

      <!-- 字体 -->
      <div class="rb-group">
        <div class="rb-group-inner">
          <div class="rb-stack">
            <div class="rb-row">
              <select class="rb-select font-family" :value="curStyle?.fontFamily || '宋体'" @change="act('fontFamily', $event.target.value)" title="字体">
                <option v-for="f in fonts" :key="f" :value="f">{{ f }}</option>
              </select>
              <select class="rb-select font-size" :value="curStyle?.fontSize || 9" @change="act('fontSize', $event.target.value)" title="字号">
                <option v-for="s in fontSizes" :key="s" :value="s">{{ s }}</option>
              </select>
              <button class="rb-mini" @click="act('fontSizeDelta', 1)" title="增大字号">A<sup>+</sup></button>
              <button class="rb-mini" @click="act('fontSizeDelta', -1)" title="减小字号">A<sup>-</sup></button>
            </div>
            <div class="rb-row">
              <button class="rb-toggle" :class="{ active: curStyle?.bold }" @click="act('bold')" title="加粗"><b>B</b></button>
              <button class="rb-toggle" :class="{ active: curStyle?.italic }" @click="act('italic')" title="倾斜"><i>I</i></button>
              <button class="rb-toggle" :class="{ active: curStyle?.underline }" @click="act('underline')" title="下划线"><u>U</u></button>
              <span class="rb-sep-v"></span>
              <div class="rb-border" ref="borderRef">
                <button class="rb-border-main" @click="act('border', 'all')" title="所有框线">
                  <svg viewBox="0 0 16 16"><rect x="1.5" y="1.5" width="13" height="13" fill="none" stroke="currentColor" stroke-width="1.4"/><path d="M8 1.5v13M1.5 8h13" stroke="currentColor" stroke-width=".8" opacity=".5"/></svg>
                </button>
                <button class="rb-border-arrow" @click.stop="toggleBorderMenu" title="边框设置">▾</button>
                <template v-if="showBorderMenu">
                  <div class="rb-menu-mask" @click="showBorderMenu = false"></div>
                  <div class="rb-border-menu" :style="borderMenuStyle">
                    <div class="rb-menu-title">边框</div>
                    <template v-for="(p, i) in borderPresets" :key="p.key || ('sep' + i)">
                      <div v-if="p.sep" class="rb-menu-sep"></div>
                      <button v-else class="rb-menu-item" @click="applyBorderPreset(p)">
                        <span class="bi-grid" :class="biClass(p)"></span>
                        <span>{{ p.label }}({{ p.shortcut }})</span>
                      </button>
                    </template>
                    <div class="rb-menu-sep"></div>
                    <label class="rb-menu-color">
                      <span>边框颜色</span>
                      <input type="color" :value="borderColorCss" @input="act('borderColor', $event.target.value)" />
                    </label>
                  </div>
                </template>
              </div>
              <label class="rb-color" title="填充色">
                <svg viewBox="0 0 24 24"><path d="M4 4h16v16H4z" fill="currentColor" opacity=".85"/></svg>
                <input type="color" :value="bgcolorCss" @input="act('bgcolor', $event.target.value)" />
              </label>
              <label class="rb-color" title="字体颜色">
                <span class="rb-letter" style="color:#e11d48">A</span>
                <input type="color" :value="forecolorCss" @input="act('forecolor', $event.target.value)" />
              </label>
            </div>
          </div>
        </div>
        <div class="rb-group-label">字体</div>
      </div>

      <!-- 对齐方式 -->
      <div class="rb-group">
        <div class="rb-group-inner">
          <div class="rb-stack">
            <div class="rb-row">
              <button class="rb-toggle" :class="{ active: curStyle?.valign === 'top' }" @click="act('valignTop')" title="顶端对齐">
                <svg viewBox="0 0 24 24"><path d="M4 4h16M7 8v11M12 8v11M17 8v11" stroke="currentColor" stroke-width="2" fill="none"/></svg>
              </button>
              <button class="rb-toggle" :class="{ active: curStyle?.valign === 'middle' }" @click="act('valignMiddle')" title="垂直居中">
                <svg viewBox="0 0 24 24"><path d="M4 12h16M7 6v12M12 6v12M17 6v12" stroke="currentColor" stroke-width="2" fill="none"/></svg>
              </button>
              <button class="rb-toggle" :class="{ active: curStyle?.valign === 'bottom' }" @click="act('valignBottom')" title="底端对齐">
                <svg viewBox="0 0 24 24"><path d="M4 20h16M7 5v11M12 5v11M17 5v11" stroke="currentColor" stroke-width="2" fill="none"/></svg>
              </button>
            </div>
            <div class="rb-row">
              <button class="rb-toggle" :class="{ active: curStyle?.align === 'left' }" @click="act('alignLeft')" title="左对齐">
                <svg viewBox="0 0 24 24"><path d="M4 6h16M4 12h11M4 18h16" stroke="currentColor" stroke-width="2" fill="none"/></svg>
              </button>
              <button class="rb-toggle" :class="{ active: curStyle?.align === 'center' }" @click="act('alignCenter')" title="水平居中">
                <svg viewBox="0 0 24 24"><path d="M4 6h16M7 12h10M4 18h16" stroke="currentColor" stroke-width="2" fill="none"/></svg>
              </button>
              <button class="rb-toggle" :class="{ active: curStyle?.align === 'right' }" @click="act('alignRight')" title="右对齐">
                <svg viewBox="0 0 24 24"><path d="M4 6h16M9 12h11M4 18h16" stroke="currentColor" stroke-width="2" fill="none"/></svg>
              </button>
            </div>
          </div>
        </div>
        <div class="rb-group-label">对齐</div>
      </div>

      <!-- 合并与数字格式 -->
      <div class="rb-group">
        <div class="rb-group-inner">
          <button class="rb-big" @click="act('mergeCenter')" title="合并居中">
            <svg viewBox="0 0 24 24"><rect x="3" y="5" width="18" height="14" fill="none" stroke="currentColor" stroke-width="2"/><path d="M7 12h10M7 12l2-2M7 12l2 2M17 12l-2-2M17 12l-2 2" stroke="currentColor" stroke-width="1.6" fill="none"/></svg>
            <span>合并居中</span>
          </button>
          <button class="rb-big" @click="act('unmerge')" title="拆分单元格">
            <svg viewBox="0 0 24 24"><rect x="3" y="5" width="18" height="14" fill="none" stroke="currentColor" stroke-width="2"/><path d="M12 5v14" stroke="currentColor" stroke-width="1.5"/></svg>
            <span>拆分</span>
          </button>
          <div class="rb-stack">
            <select class="rb-select" :value="curCell?.dataType || 'string'" @change="act('dataType', $event.target.value)" title="数据类型">
              <option value="string">文本</option><option value="number">数值</option>
              <option value="date">日期</option><option value="boolean">布尔</option>
            </select>
            <input class="rb-input" :value="curStyle?.format || ''" placeholder="数字格式 #,##0.00" @change="act('format', $event.target.value)" title="数字格式" />
          </div>
        </div>
        <div class="rb-group-label">单元格</div>
      </div>

      <!-- 单元格值类型 -->
      <div class="rb-group">
        <div class="rb-group-inner">
          <button v-for="v in valueTypes" :key="v.key" class="rb-type" :class="{ active: curCell?.value?.type === v.key }" @click="act('type', v.key)" :title="v.tip">
            <svg viewBox="0 0 24 24" v-html="v.icon"></svg>
            <span>{{ v.label }}</span>
          </button>
        </div>
        <div class="rb-group-label">值类型</div>
      </div>
    </div>

    <!-- ===== 插入 ===== -->
    <div v-if="activeTab === 'insert'" class="ribbon-body">
      <div class="rb-group">
        <div class="rb-group-inner">
          <button class="rb-big" @click="act('insertRowBelow')"><svg viewBox="0 0 24 24"><path d="M3 8h18M3 16h18M12 4v16M8 16l4 4 4-4" stroke="currentColor" stroke-width="1.8" fill="none"/></svg><span>插入行</span></button>
          <button class="rb-big" @click="act('insertColRight')"><svg viewBox="0 0 24 24"><path d="M8 3v18M16 3v18M4 12h16M16 8l4 4-4 4" stroke="currentColor" stroke-width="1.8" fill="none"/></svg><span>插入列</span></button>
          <button class="rb-big" @click="act('deleteRow')"><svg viewBox="0 0 24 24"><path d="M3 8h18M3 16h18M9 8v8M15 8v8" stroke="currentColor" stroke-width="1.8" fill="none"/></svg><span>删除行</span></button>
          <button class="rb-big" @click="act('deleteCol')"><svg viewBox="0 0 24 24"><path d="M8 3v18M16 3v18M8 9v6M16 9v6" stroke="currentColor" stroke-width="1.8" fill="none"/></svg><span>删除列</span></button>
        </div>
        <div class="rb-group-label">行与列</div>
      </div>
      <div class="rb-group">
        <div class="rb-group-inner">
          <button class="rb-big" @click="act('type','image')" title="插入图片"><svg viewBox="0 0 24 24"><rect x="3" y="4" width="18" height="16" rx="2" fill="none" stroke="currentColor" stroke-width="2"/><circle cx="8.5" cy="9.5" r="1.5" fill="currentColor"/><path d="M4 18l5-5 4 4 3-3 4 4" stroke="currentColor" stroke-width="1.8" fill="none"/></svg><span>图片</span></button>
          <button class="rb-big" @click="act('type','zxing')" title="插入二维码/条码"><svg viewBox="0 0 24 24"><rect x="3" y="3" width="7" height="7" fill="none" stroke="currentColor" stroke-width="2"/><rect x="14" y="3" width="7" height="7" fill="none" stroke="currentColor" stroke-width="2"/><rect x="3" y="14" width="7" height="7" fill="none" stroke="currentColor" stroke-width="2"/><path d="M14 14h3v3h-3zM19 19h2v2h-2zM17 18h2M14 21h3" stroke="currentColor" stroke-width="2"/></svg><span>二维码</span></button>
          <button class="rb-big" @click="act('settings')" title="报表设置"><svg viewBox="0 0 24 24"><circle cx="12" cy="12" r="3" fill="none" stroke="currentColor" stroke-width="2"/><path d="M12 2v3M12 19v3M2 12h3M19 12h3M5 5l2 2M17 17l2 2M19 5l-2 2M7 17l-2 2" stroke="currentColor" stroke-width="1.8"/></svg><span>报表设置</span></button>
          <button class="rb-big" @click="act('hyperlink')" title="超链接"><svg viewBox="0 0 24 24"><path d="M10 13a5 5 0 0 0 7.5.5l3-3a5 5 0 0 0-7-7l-1.7 1.7" stroke="currentColor" stroke-width="2" fill="none"/><path d="M14 11a5 5 0 0 0-7.5-.5l-3 3a5 5 0 0 0 7 7l1.7-1.7" stroke="currentColor" stroke-width="2" fill="none"/></svg><span>超链接</span></button>
        </div>
        <div class="rb-group-label">元素</div>
      </div>
    </div>

    <!-- ===== 公式 ===== -->
    <div v-if="activeTab === 'formula'" class="ribbon-body">
      <div class="rb-group">
        <div class="rb-group-inner">
          <button class="rb-big" @click="act('type','expression')"><svg viewBox="0 0 24 24"><path d="M5 5h14M5 12h14M5 19h14" stroke="currentColor" stroke-width="2"/><path d="M12 3v18" stroke="currentColor" stroke-width="1.5"/></svg><span>表达式</span></button>
          <button class="rb-big" @click="act('validateExpr')" title="校验当前表达式"><svg viewBox="0 0 24 24"><path d="M9 11l3 3L22 4" stroke="currentColor" stroke-width="2" fill="none"/><path d="M21 12v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11" stroke="currentColor" stroke-width="2" fill="none"/></svg><span>校验</span></button>
          <button class="rb-big" @click="act('type','dataset')"><svg viewBox="0 0 24 24"><ellipse cx="12" cy="6" rx="8" ry="3" fill="none" stroke="currentColor" stroke-width="2"/><path d="M4 6v6c0 1.7 3.6 3 8 3s8-1.3 8-3V6M4 12v6c0 1.7 3.6 3 8 3s8-1.3 8-3v-6" stroke="currentColor" stroke-width="2" fill="none"/></svg><span>数据集</span></button>
        </div>
        <div class="rb-group-label">数据绑定</div>
      </div>
      <div class="rb-group">
        <div class="rb-group-inner">
          <button class="rb-big" @click="act('expandRight')"><svg viewBox="0 0 24 24"><path d="M4 12h16M16 8l4 4-4 4" stroke="currentColor" stroke-width="2" fill="none"/></svg><span>右展开</span></button>
          <button class="rb-big" @click="act('expandDown')"><svg viewBox="0 0 24 24"><path d="M12 4v16M8 16l4 4 4-4" stroke="currentColor" stroke-width="2" fill="none"/></svg><span>下展开</span></button>
          <button class="rb-big" @click="act('expandNone')"><svg viewBox="0 0 24 24"><circle cx="12" cy="12" r="8" fill="none" stroke="currentColor" stroke-width="2"/><path d="M6 18L18 6" stroke="currentColor" stroke-width="2"/></svg><span>不展开</span></button>
        </div>
        <div class="rb-group-label">展开</div>
      </div>
    </div>

    <!-- ===== 视图 ===== -->
    <div v-if="activeTab === 'view'" class="ribbon-body">
      <div class="rb-group">
        <div class="rb-group-inner">
          <button class="rb-big" @click="act('undo')" title="撤销 (Ctrl+Z)"><svg viewBox="0 0 24 24"><path d="M9 14L4 9l5-5" stroke="currentColor" stroke-width="2" fill="none"/><path d="M4 9h11a5 5 0 0 1 0 10h-3" stroke="currentColor" stroke-width="2" fill="none"/></svg><span>撤销</span></button>
          <button class="rb-big" @click="act('redo')" title="重做 (Ctrl+Y)"><svg viewBox="0 0 24 24"><path d="M15 14l5-5-5-5" stroke="currentColor" stroke-width="2" fill="none"/><path d="M20 9H9a5 5 0 0 0 0 10h3" stroke="currentColor" stroke-width="2" fill="none"/></svg><span>重做</span></button>
          <button class="rb-big" @click="act('settings')"><svg viewBox="0 0 24 24"><path d="M4 4h16v16H4z" fill="none" stroke="currentColor" stroke-width="2"/><path d="M4 9h16M9 4v16" stroke="currentColor" stroke-width="1.5"/></svg><span>页面设置</span></button>
        </div>
        <div class="rb-group-label">工作区</div>
      </div>
    </div>

    <!-- 编辑栏（公式栏） -->
    <div class="xl-formula-bar">
      <span class="xl-namebox">{{ cellDisplayName || '—' }}</span>
      <span class="xl-fx">fx</span>
      <input class="xl-formula-input" :value="formulaValue" :placeholder="cellHint" @change="onFormulaChange" />
      <span class="xl-type-hint">{{ typeLabel }}</span>
    </div>
  </div>
</template>

<script setup>
import { computed, ref } from 'vue'
import { useReportStore } from '../../stores/report'
import { rgbToCss } from '../../utils/reportModel'

const store = useReportStore()
const emit = defineEmits(['action'])

const activeTab = ref('home')
const tabs = [
  { key: 'home', label: '开始' },
  { key: 'insert', label: '插入' },
  { key: 'formula', label: '公式' },
  { key: 'view', label: '视图' }
]

const fonts = ['宋体', '微软雅黑', '黑体', '楷体', 'Arial', 'Times New Roman', 'Courier New']
const fontSizes = [7, 8, 9, 10, 11, 12, 14, 16, 18, 20, 24, 28, 36]

const valueTypes = [
  { key: 'simple', label: '文本', tip: '普通文本值', icon: '<path d="M5 5h14M5 12h14M5 19h9" stroke="currentColor" stroke-width="2" fill="none"/>' },
  { key: 'expression', label: '表达式', tip: '表达式计算', icon: '<path d="M4 6h6l3 12h7M17 6h3" stroke="currentColor" stroke-width="2" fill="none"/>' },
  { key: 'dataset', label: '数据集', tip: '绑定数据集字段', icon: '<ellipse cx="12" cy="6" rx="8" ry="3" fill="none" stroke="currentColor" stroke-width="2"/><path d="M4 6v6c0 1.7 3.6 3 8 3s8-1.3 8-3V6" stroke="currentColor" stroke-width="2" fill="none"/>' },
  { key: 'image', label: '图片', tip: '插入图片', icon: '<rect x="3" y="4" width="18" height="16" rx="2" fill="none" stroke="currentColor" stroke-width="2"/><circle cx="8.5" cy="9.5" r="1.5" fill="currentColor"/>' },
  { key: 'zxing', label: '二维码', tip: '二维码/条码', icon: '<rect x="3" y="3" width="7" height="7" fill="none" stroke="currentColor" stroke-width="2"/><rect x="14" y="14" width="7" height="7" fill="none" stroke="currentColor" stroke-width="2"/><path d="M14 3h7v7" stroke="currentColor" stroke-width="2" fill="none"/>' }
]

const curCell = computed(() => store.selectedCell || null)
const curStyle = computed(() => curCell.value?.cellStyle || null)
const cellDisplayName = computed(() => store.cellDisplayName || '')
const typeLabel = computed(() => {
  const t = curCell.value?.value?.type
  return { simple: '文本', expression: '表达式', dataset: '数据集', image: '图片', zxing: '二维码' }[t] || '—'
})
const formulaValue = computed(() => {
  const v = curCell.value?.value
  if (!v) return ''
  if (v.type === 'dataset') return v.datasetName ? `${v.datasetName}.${v.aggregate}(${v.property || ''})` : ''
  return v.value || ''
})
const cellHint = computed(() => '输入文本；在「公式」页签或右侧属性面板可切换为表达式/数据集/图片/二维码')
const forecolorCss = computed(() => rgbToCss(curStyle.value?.forecolor || '0,0,0'))
const bgcolorCss = computed(() => rgbToCss(curStyle.value?.bgcolor || '255,255,255'))
const borderColorCss = computed(() => rgbToCss(curStyle.value?.bottomBorder?.color || '0,0,0'))

// ===== Excel 风格边框下拉 =====
const borderRef = ref(null)
const showBorderMenu = ref(false)
const borderMenuStyle = ref({})
const borderPresets = [
  { key: 'none', label: '无框线', shortcut: 'N', sides: [] },
  { key: 'all', label: '所有框线', shortcut: 'A', sides: ['t', 'r', 'b', 'l'] },
  { key: 'outer', label: '外侧框线', shortcut: 'S', sides: ['t', 'r', 'b', 'l'] },
  { key: 'thick', label: '粗匣框线', shortcut: 'T', sides: ['t', 'r', 'b', 'l'], thick: true },
  { key: 'grid', label: '全表框线', shortcut: 'Q', sides: ['t', 'r', 'b', 'l'] },
  { sep: true },
  { key: 'bottom', label: '下框线', shortcut: 'O', sides: ['b'] },
  { key: 'top', label: '上框线', shortcut: 'P', sides: ['t'] },
  { key: 'left', label: '左框线', shortcut: 'L', sides: ['l'] },
  { key: 'right', label: '右框线', shortcut: 'R', sides: ['r'] }
]
function toggleBorderMenu() {
  if (showBorderMenu.value) { showBorderMenu.value = false; return }
  const r = borderRef.value?.getBoundingClientRect()
  borderMenuStyle.value = {
    top: (r ? r.bottom + 4 : 140) + 'px',
    left: (r ? Math.max(8, Math.min(r.left, window.innerWidth - 236)) : 300) + 'px'
  }
  showBorderMenu.value = true
}
function biClass(p) {
  return {
    'bi-t': p.sides.includes('t'),
    'bi-r': p.sides.includes('r'),
    'bi-b': p.sides.includes('b'),
    'bi-l': p.sides.includes('l'),
    'bi-thick': !!p.thick
  }
}
function applyBorderPreset(p) {
  if (p.key === 'grid') emit('action', 'borderGrid')
  else act('border', p.key)
  showBorderMenu.value = false
}

function act(action, arg) { emit('action', action, arg) }
function onFormulaChange(e) {
  const v = curCell.value?.value
  if (v && (v.type === 'simple' || v.type === 'expression')) emit('action', 'setFormula', e.target.value)
}
</script>
