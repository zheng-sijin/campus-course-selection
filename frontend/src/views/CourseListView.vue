<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { Search } from '@element-plus/icons-vue'
import { getCourses, type CourseVO } from '@/api/course'

const loading = ref(false)
const courses = ref<CourseVO[]>([])
const total = ref(0)
const query = reactive({
  page: 1,
  size: 10,
  keyword: ''
})

const typeLabels: Record<string, string> = {
  REQUIRED: '必修',
  ELECTIVE: '选修',
  GENERAL: '通识'
}

const typeTags: Record<string, 'danger' | 'warning' | 'success'> = {
  REQUIRED: 'danger',
  ELECTIVE: 'warning',
  GENERAL: 'success'
}

async function load() {
  loading.value = true
  try {
    const { data: response } = await getCourses({
      page: query.page,
      size: query.size,
      keyword: query.keyword.trim() || undefined
    })
    courses.value = response.data.records
    total.value = response.data.total
  } catch {
    // 错误提示已由 request.ts 统一处理
  } finally {
    loading.value = false
  }
}

function onSearch() {
  query.page = 1
  load()
}

onMounted(load)
</script>

<template>
  <div class="course-list">
    <el-card shadow="never">
      <div class="toolbar">
        <el-input
          v-model="query.keyword"
          class="search-input"
          placeholder="按课程名称或编号搜索"
          clearable
          @keyup.enter="onSearch"
        >
          <template #prefix>
            <el-icon><Search /></el-icon>
          </template>
        </el-input>
        <el-button type="primary" @click="onSearch">查询</el-button>
      </div>

      <el-table v-loading="loading" :data="courses" stripe>
        <el-table-column prop="code" label="课程编号" width="120" />
        <el-table-column prop="name" label="课程名称" min-width="160" />
        <el-table-column label="类型" width="90">
          <template #default="{ row }">
            <el-tag :type="typeTags[row.courseType] ?? 'info'" size="small">
              {{ typeLabels[row.courseType] ?? row.courseType }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="credit" label="学分" width="80" />
        <el-table-column prop="hours" label="学时" width="80" />
        <el-table-column prop="departmentName" label="开课学院" min-width="160" />
        <el-table-column prop="description" label="课程简介" min-width="240" show-overflow-tooltip />
      </el-table>

      <div class="pagination">
        <el-pagination
          v-model:current-page="query.page"
          v-model:page-size="query.size"
          :total="total"
          layout="total, prev, pager, next"
          @current-change="load"
        />
      </div>
    </el-card>
  </div>
</template>

<style scoped>
.toolbar {
  display: flex;
  gap: 12px;
  margin-bottom: 16px;
}

.search-input {
  width: 320px;
}

.pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>
