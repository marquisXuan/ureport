<template>
  <div class="vm-mask" @click.self="$emit('close')">
    <div class="cat-dialog">
      <div class="vm-head"><b>报表分类管理</b><button class="vm-close" @click="$emit('close')">×</button></div>
      <div class="cat-body">
        <div class="cat-form">
          <input v-model="draft.name" placeholder="分类名称" />
          <select v-model="draft.parentId"><option value="">顶级分类</option><option v-for="c in flatOptions" :key="c.id" :value="c.id">{{ c.indent }}{{ c.name }}</option></select>
          <input v-model.number="draft.sortNo" type="number" placeholder="排序" class="cat-sort" />
          <button class="hp-btn primary" @click="save">{{ draft.id ? '更新' : '＋ 添加' }}</button>
          <button v-if="draft.id" class="hp-btn" @click="reset">取消</button>
        </div>
        <table class="hp-table cat-table">
          <thead><tr><th>分类名称</th><th>上级</th><th>排序</th><th style="width:120px">操作</th></tr></thead>
          <tbody>
            <tr v-for="c in flatOptions" :key="c.id">
              <td>{{ c.indent }}{{ c.name }}</td>
              <td>{{ parentName(c.parentId) || '—' }}</td>
              <td>{{ c.sortNo }}</td>
              <td><button class="hp-btn small" @click="edit(c)">编辑</button> <button class="hp-btn small danger" @click="remove(c)">删除</button></td>
            </tr>
            <tr v-if="!flatOptions.length"><td colspan="4" class="empty-row">暂无分类</td></tr>
          </tbody>
        </table>
      </div>
    </div>
    <div v-if="toast" class="toast">{{ toast }}</div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { api } from '../../api'
const emit = defineEmits(['close', 'changed'])
const list = ref([])
const draft = ref(blank())
const toast = ref('')
let timer
function blank() { return { id: null, name: '', parentId: '', sortNo: 0 } }
function notify(m) { toast.value = m; clearTimeout(timer); timer = setTimeout(() => toast.value = '', 3000) }

const flatOptions = computed(() => {
  const out = []
  const walk = (parent, depth) => {
    for (const c of list.value.filter(x => (x.parentId || '') === parent).sort((a,b) => (a.sortNo||0)-(b.sortNo||0))) {
      out.push({ ...c, indent: '　'.repeat(depth) + (depth ? '└ ' : '') })
      walk(c.id, depth + 1)
    }
  }
  walk('', 0)
  return out
})
function parentName(id) { return (list.value.find(c => c.id === id) || {}).name || '' }

async function load() { try { list.value = (await api.adminCategories()).data || [] } catch (e) { notify('加载失败：' + e.message) } }
function edit(c) { draft.value = { id: c.id, name: c.name, parentId: c.parentId || '', sortNo: c.sortNo || 0 } }
function reset() { draft.value = blank() }
async function save() {
  if (!draft.value.name.trim()) { notify('请输入分类名称'); return }
  try {
    await api.saveCategory({ ...draft.value, sortNo: draft.value.sortNo || 0 })
    notify('✓ 已保存'); reset(); await load(); emit('changed')
  } catch (e) { notify('保存失败：' + e.message) }
}
async function remove(c) {
  if (!confirm('确定删除分类「' + c.name + '」？使用该分类的报表会变为未分类。')) return
  try { await api.deleteCategory(c.id); notify('✓ 已删除'); await load(); emit('changed') }
  catch (e) { notify('删除失败：' + e.message) }
}
onMounted(load)
</script>
