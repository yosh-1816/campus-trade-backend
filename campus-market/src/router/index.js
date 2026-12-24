import { createRouter, createWebHistory } from 'vue-router'
// Layout 首屏必需，保持静态；各页面按需加载，减小首屏 JS 体积
import Layout from '../layout/index.vue'

const Login = () => import('../views/login/index.vue')
const Register = () => import('../views/register/index.vue')
const Home = () => import('../views/home/index.vue')
const Goods = () => import('../views/goods/index.vue')
const Order = () => import('../views/order/index.vue')
const Message = () => import('../views/message/index.vue')
const User = () => import('../views/user/index.vue')
const System = () => import('../views/system/index.vue')
const Favorite = () => import('../views/favorite/index.vue')
const Report = () => import('../views/report/index.vue')


const routes = [
      { path: '/register', component: Register },
  { path: '/login', component: Login },
  {
    path: '/',
    component: Layout,
    redirect: '/home',
    children: [
      { path: 'home', component: Home },
      { path: 'goods', component: Goods },
      { path: 'order', component: Order },
      { path: 'message', component: Message },
      { path: 'favorite', component: Favorite },
      { path: 'report', component: Report },
      { path: 'user', component: User },
      { path: 'system', component: System }
    ]
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

// 登录守卫 + 角色守卫
router.beforeEach((to, from, next) => {
  const userId = localStorage.getItem('userId')
  const role = localStorage.getItem('role') || 'USER'
  const publicPaths = ['/login', '/register']
  const adminPaths = ['/user', '/system', '/report']

  if (!publicPaths.includes(to.path) && !userId) {
    // 未登录：除登录/注册外一律跳登录
    next('/login')
  } else if (publicPaths.includes(to.path) && userId) {
    // 已登录访问登录/注册：跳首页
    next('/home')
  } else if (adminPaths.includes(to.path) && role !== 'ADMIN') {
    // 普通用户访问管理员页面：拦截回首页
    next('/home')
  } else {
    next()
  }
})


export default router
