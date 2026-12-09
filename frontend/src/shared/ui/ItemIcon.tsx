import { useState } from "react";

interface ItemIconProps {
  itemId: number;
  iconFileId?: number | null;
  name: string;
  size?: "normal" | "large";
}

export function ItemIcon({ itemId, iconFileId, name, size = "normal" }: ItemIconProps) {
  const [unavailable, setUnavailable] = useState(false);
  const hasRemoteIcon = typeof iconFileId === "number" && iconFileId > 0 && !unavailable;
  const className = size === "large" ? "item-icon item-icon--large" : "item-icon";

  return <span className={className} aria-hidden="true">
    {hasRemoteIcon
      ? <img src={`/api/item-icons/${itemId}`} alt="" onError={() => setUnavailable(true)} />
      : name.slice(0, 1).toUpperCase()}
  </span>;
}
