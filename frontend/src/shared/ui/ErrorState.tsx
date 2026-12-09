export function ErrorState({ message, onRetry }: { message: string; onRetry?: () => void }) {
  return <div className="state-panel state-panel--error" role="alert">
    <span>{message}</span>{onRetry && <button className="button button--quiet" onClick={onRetry}>Try again</button>}
  </div>;
}
