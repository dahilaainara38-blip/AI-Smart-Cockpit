import { createRouter, createWebHistory } from "vue-router";
import CockpitDashboard from "../views/CockpitDashboard.vue";
import MobileLayout from "../layouts/MobileLayout.vue";
import MobileHome from "../views/mobile/MobileHome.vue";
import MobileControl from "../views/mobile/MobileControl.vue";
import MobileAssistant from "../views/mobile/MobileAssistant.vue";
import MobileMemory from "../views/mobile/MobileMemory.vue";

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
    {
      path: "/mobile",
      component: MobileLayout,
      children: [
        {
          path: "",
          name: "mobile-home",
          component: MobileHome,
        },
        {
          path: "control",
          name: "mobile-control",
          component: MobileControl,
        },
        {
          path: "assistant",
          name: "mobile-assistant",
          component: MobileAssistant,
        },
        {
          path: "memory",
          name: "mobile-memory",
          component: MobileMemory,
        },
      ],
    },
  ],
});

export default router;
