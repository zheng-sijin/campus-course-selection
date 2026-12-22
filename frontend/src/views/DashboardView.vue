<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'
import * as echarts from 'echarts'

const chartRef = ref<HTMLDivElement | null>(null)
let chart: echarts.ECharts | null = null

const option: echarts.EChartsOption = {
  tooltip: { trigger: 'axis' },
  legend: { data: ['选课成功率(%)', '平均响应(ms)'] },
  grid: { left: 40, right: 20, top: 40, bottom: 30 },
  xAxis: {
    type: 'category',
    data: ['09:00', '09:05', '09:10', '09:15', '09:20', '09:25', '09:30']
  },
  yAxis: [{ type: 'value' }],
  series: [
    {
      name: '选课成功率(%)',
      type: 'line',
      smooth: true,
      data: [100, 99.8, 99.5, 99.1, 99.6, 99.9, 100]
    },
    {
      name: '平均响应(ms)',
      type: 'line',
      smooth: true,
      data: [42, 58, 96, 132, 88, 61, 45]
    }
  ]
}

function handleResize() {
  chart?.resize()
}

onMounted(() => {
  if (!chartRef.value) return
  chart = echarts.init(chartRef.value)
  chart.setOption(option)
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  chart?.dispose()
  chart = null
})
</script>

<template>
  <div class="dashboard">
    <el-alert
      type="info"
      :closable="false"
      show-icon
      title="当前为骨架示例看板，图表数据为占位值。Step 6/8 接入统计接口与压测数据后替换。"
    />

    <div class="stat-row">
      <el-card shadow="hover">
        <div class="stat-label">本周选课人次</div>
        <div class="stat-value">12,480</div>
      </el-card>
      <el-card shadow="hover">
        <div class="stat-label">平均响应时间</div>
        <div class="stat-value">86 <span class="unit">ms</span></div>
      </el-card>
      <el-card shadow="hover">
        <div class="stat-label">缓存命中率</div>
        <div class="stat-value">94.2 <span class="unit">%</span></div>
      </el-card>
      <el-card shadow="hover">
        <div class="stat-label">超卖次数</div>
        <div class="stat-value">0</div>
      </el-card>
    </div>

    <el-card shadow="never">
      <template #header>选课高峰监控（示例数据）</template>
      <div ref="chartRef" class="chart"></div>
    </el-card>
  </div>
</template>

<style scoped>
.dashboard {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.stat-row {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 16px;
}

.stat-label {
  font-size: 13px;
  color: #909399;
}

.stat-value {
  margin-top: 10px;
  font-size: 28px;
  font-weight: 600;
}

.unit {
  font-size: 14px;
  font-weight: 400;
  color: #909399;
}

.chart {
  height: 340px;
  width: 100%;
}
</style>
