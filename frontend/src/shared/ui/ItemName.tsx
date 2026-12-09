interface ItemNameProps {
  name: string;
  quality: number | null;
}

export function ItemName({ name, quality }: ItemNameProps) {
  return <span className="item-name" data-quality={quality ?? undefined}>{name}</span>;
}
