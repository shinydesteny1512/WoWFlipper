export function LoadingState({ label = "Loading market data …" }: { label?: string }) {
  return <div className="state-panel" role="status"><span className="spinner" />{label}</div>;
}
