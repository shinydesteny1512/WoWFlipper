import type { RouteObject } from "react-router";
import { RootErrorBoundary, RootLayout, rootLoader } from "./RootLayout";
import { RouteErrorBoundary, RouteLoading } from "./routeSupport";
import { DashboardPage, dashboardLoader } from "../features/dashboard/route";
import { FlipsPage, flipsLoader } from "../features/flips/route";
import { ItemPage, itemLoader } from "../features/item/route";
import { MarketPage, marketLoader } from "../features/market/route";
import { CraftingPage, craftingLoader } from "../features/crafting/route";
import { BudgetPlannerPage } from "../features/budget-planner/route";

export const appRoutes: RouteObject[] = [
  {
    path: "/",
    id: "root",
    Component: RootLayout,
    loader: rootLoader,
    ErrorBoundary: RootErrorBoundary,
    HydrateFallback: RouteLoading,
    children: [
      { index: true, loader: dashboardLoader, Component: DashboardPage, ErrorBoundary: RouteErrorBoundary, HydrateFallback: RouteLoading },
      { path: "market", loader: marketLoader, Component: MarketPage, ErrorBoundary: RouteErrorBoundary, HydrateFallback: RouteLoading },
      { path: "items/:itemKey", loader: itemLoader, Component: ItemPage, ErrorBoundary: RouteErrorBoundary, HydrateFallback: RouteLoading },
      { path: "flips", loader: flipsLoader, Component: FlipsPage, ErrorBoundary: RouteErrorBoundary, HydrateFallback: RouteLoading },
      { path: "budget-planner", Component: BudgetPlannerPage, ErrorBoundary: RouteErrorBoundary },
      { path: "crafting", loader: craftingLoader, Component: CraftingPage, ErrorBoundary: RouteErrorBoundary, HydrateFallback: RouteLoading },
    ],
  },
];
