import { isRouteErrorResponse, useRouteError } from "react-router";
import { ErrorState } from "../shared/ui/ErrorState";
import { LoadingState } from "../shared/ui/LoadingState";
export function RouteErrorBoundary() {
  const error = useRouteError();
  const message = isRouteErrorResponse(error) ? error.statusText || `HTTP ${error.status}` : error instanceof Error ? error.message : "Unknown error";
  return <ErrorState message={message} onRetry={() => window.location.reload()}/>;
}

export function RouteLoading() { return <LoadingState/>; }
