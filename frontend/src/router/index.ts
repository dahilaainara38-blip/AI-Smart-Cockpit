import { createRouter, createWebHistory } from "vue-router";
import CockpitDashboard from "../views/CockpitDashboard.vue";

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: "/",
      redirect: "/cockpit",
    },
    {
      path: "/cockpit",
      name: "cockpit",
      component: CockpitDashboard,
    },
  ],
});

export default router;
