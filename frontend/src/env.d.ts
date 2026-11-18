/**
 * TypeScript 环境声明文件（仅用于类型检查，不产生运行时代码）
 * 作用：
 *  - 引用 vite/client，让 import.meta.env 等 Vite 环境变量获得类型提示；
 *  - 声明 *.vue 模块，让 TS 理解导入的 .vue 文件是 Vue 组件，消除类型报错。
 */
/// <reference types="vite/client" />

declare module '*.vue' {
  import type { DefineComponent } from 'vue'
  const component: DefineComponent<{}, {}, any>
  export default component
}
