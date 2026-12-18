export function SnapshotEmptyState() {
  return <div className="welcome-panel">
    <div className="welcome-icon" aria-hidden="true">⌕</div>
    <div>
      <h2>Your first snapshot is missing</h2>
      <p>Run a full Auctionator scan in WoW. Then save the SavedVariables with /reload or by logging out, and sync them here.</p>
    </div>
  </div>;
}
