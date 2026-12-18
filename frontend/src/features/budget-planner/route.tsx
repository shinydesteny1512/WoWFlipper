import { useRouteLoaderData } from "react-router";
import type { SnapshotStatus } from "../../types";
import { SnapshotEmptyState } from "../../shared/ui/SnapshotEmptyState";
import { BudgetPlanner } from "./BudgetPlanner";

export function BudgetPlannerPage() {
  const { snapshot } = useRouteLoaderData("root") as { snapshot: SnapshotStatus };
  return <>
    <section className="page-heading">
      <div>
        <h1>Flip Budget Planner</h1>
        <p>Enter your gold budget to find affordable flips with the highest combined estimated profit.</p>
      </div>
    </section>
    {snapshot.status === "empty" ? <SnapshotEmptyState/> : <BudgetPlanner/>}
  </>;
}
