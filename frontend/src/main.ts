/**
 * 应用入口文件
 * 职责：创建 Vue 应用实例，挂载核心插件后把根组件渲染到 #app。
 * 挂载的插件：
 *  - Pinia：全局状态管理（登录用户信息、权限）；
 *  - Router：页面路由，决定当前渲染哪个业务页面；
 *  - Element Plus：UI 组件库，并统一切换为中文语言包（zhCn）。
 * 最后再全局注册图标并挂载应用。
 */
import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import 'element-plus/dist/index.css'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'
import App from './App.vue'
import router from './router'
import './styles/index.css'

const app = createApp(App)

app.use(createPinia())
app.use(router)
app.use(ElementPlus, { locale: zhCn })

// 全局注册 Element Plus 图标：使模板中可直接用图标名作为组件，无需逐个引入
for (const [key, component] of Object.entries(ElementPlusIconsVue)) {
  app.component(key, component)
}

app.mount('#app')
