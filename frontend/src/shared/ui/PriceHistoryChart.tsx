import { useState } from "react";
import type { KeyboardEvent, PointerEvent } from "react";
import type { PriceHistoryPoint } from "../../types";

const chartWidth = 760;
const chartHeight = 300;
const plotLeft = 76;
const plotRight = 20;
const plotTop = 18;
const plotBottom = 48;

export function PriceHistoryChart({ points }: { points: PriceHistoryPoint[] }) {
  const [activeIndex, setActiveIndex] = useState<number | null>(null);

  if (!points.length) return <div className="empty-chart">No price history is available for this item yet.</div>;

  const rawMin = Math.min(...points.map((point) => point.minPriceCopper));
  const rawMax = Math.max(...points.map((point) => point.maxPriceCopper));
  const padding = Math.max((rawMax - rawMin) * 0.1, rawMax * 0.02, 100);
  const min = Math.max(0, rawMin - padding);
  const max = rawMax + padding;
  const range = Math.max(max - min, 1);
  const plotWidth = chartWidth - plotLeft - plotRight;
  const plotHeight = chartHeight - plotTop - plotBottom;
  const x = (index: number) => points.length === 1
    ? plotLeft + plotWidth / 2
    : plotLeft + (index * plotWidth) / (points.length - 1);
  const y = (value: number) => plotTop + ((max - value) / range) * plotHeight;
  const lowLine = points.map((point, index) => `${x(index)},${y(point.minPriceCopper)}`).join(" ");
  const highLine = points.map((point, index) => `${x(index)},${y(point.maxPriceCopper)}`).join(" ");
  const rangeArea = [
    ...points.map((point, index) => `${x(index)},${y(point.maxPriceCopper)}`),
    ...points.map((point, reverseIndex) => {
      const index = points.length - reverseIndex - 1;
      return `${x(index)},${y(point.minPriceCopper)}`;
    }),
  ].join(" ");
  const xTickIndexes = [...new Set(Array.from({ length: Math.min(points.length, 5) }, (_, index) =>
    Math.round(index * (points.length - 1) / Math.max(Math.min(points.length, 5) - 1, 1))))];
  const activePoint = activeIndex === null ? null : points[activeIndex];
  const activeX = activeIndex === null ? 0 : x(activeIndex);
  const tooltipLeft = activeIndex === null ? 0 : Math.min(90, Math.max(10, (activeX / chartWidth) * 100));
  const tooltipTop = activePoint ? Math.max(2, (y(activePoint.maxPriceCopper) / chartHeight) * 100 - 22) : 0;

  function handlePointerMove(event: PointerEvent<SVGSVGElement>) {
    if (points.length === 1) {
      setActiveIndex(0);
      return;
    }
    const bounds = event.currentTarget.getBoundingClientRect();
    const chartX = ((event.clientX - bounds.left) / bounds.width) * chartWidth;
    const nearestIndex = Math.round(((chartX - plotLeft) / plotWidth) * (points.length - 1));
    setActiveIndex(Math.max(0, Math.min(points.length - 1, nearestIndex)));
  }

  function handleKeyDown(event: KeyboardEvent<SVGSVGElement>) {
    if (event.key === "ArrowLeft" || event.key === "ArrowRight" || event.key === "Home" || event.key === "End") {
      event.preventDefault();
      const currentIndex = activeIndex ?? 0;
      const nextIndex = event.key === "Home" ? 0
        : event.key === "End" ? points.length - 1
          : Math.max(0, Math.min(points.length - 1, currentIndex + (event.key === "ArrowRight" ? 1 : -1)));
      setActiveIndex(nextIndex);
    }
  }

  return <div className="chart-wrap">
    <div className="price-chart-container">
      <svg
        className="price-chart"
        viewBox={`0 0 ${chartWidth} ${chartHeight}`}
        preserveAspectRatio="none"
        role="group"
        aria-label="Interactive item price history. Use the left and right arrow keys to inspect dates."
        tabIndex={0}
        onPointerMove={handlePointerMove}
        onPointerLeave={() => setActiveIndex(null)}
        onKeyDown={handleKeyDown}
      >
        <defs>
          <linearGradient id="chartFill" x1="0" x2="0" y1="0" y2="1">
            <stop offset="0" stopColor="#6bd49c" stopOpacity=".17" />
            <stop offset="1" stopColor="#6bd49c" stopOpacity=".025" />
          </linearGradient>
        </defs>
        {Array.from({ length: 5 }, (_, index) => {
          const value = max - (range * index) / 4;
          const tickY = y(value);
          return <g key={value}>
            <line x1={plotLeft} x2={chartWidth - plotRight} y1={tickY} y2={tickY} className="chart-grid" />
            <text x={plotLeft - 10} y={tickY + 3} textAnchor="end" className="chart-axis-label">{formatGoldAxis(value)}</text>
          </g>;
        })}
        <line x1={plotLeft} x2={chartWidth - plotRight} y1={chartHeight - plotBottom} y2={chartHeight - plotBottom} className="chart-axis" />
        <polygon points={rangeArea} fill="url(#chartFill)" />
        <polyline points={highLine} fill="none" className="chart-high-line" />
        <polyline points={lowLine} fill="none" className="chart-line" />
        {xTickIndexes.map((index) => <text key={points[index].day} x={x(index)} y={chartHeight - 15} textAnchor="middle" className="chart-axis-label">
          {formatShortDate(points[index].day)}
        </text>)}
        {activePoint && <g className="chart-hover-marker" pointerEvents="none">
          <line x1={activeX} x2={activeX} y1={plotTop} y2={chartHeight - plotBottom} className="chart-crosshair" />
          <circle cx={activeX} cy={y(activePoint.maxPriceCopper)} r="4" className="chart-high-dot" />
          <circle cx={activeX} cy={y(activePoint.minPriceCopper)} r="4.5" className="chart-dot" />
        </g>}
      </svg>
      {activePoint && <div className={`chart-tooltip${activeIndex !== null && activeIndex > points.length / 2 ? " chart-tooltip--left" : ""}`} style={{ left: `${tooltipLeft}%`, top: `${tooltipTop}%` }} role="status">
        <strong>{formatFullDate(activePoint.day)}</strong>
        <span><i className="tooltip-dot tooltip-dot--low" />Low <b>{formatGoldSilverCopper(activePoint.minPriceCopper)}</b></span>
        <span><i className="tooltip-dot tooltip-dot--high" />High <b>{formatGoldSilverCopper(activePoint.maxPriceCopper)}</b></span>
        <span className="chart-tooltip-quantity">Available <b>{activePoint.availableQuantity.toLocaleString("en-US")}</b></span>
      </div>}
    </div>
    <div className="chart-legend">
      <span><i className="legend-dot" />Daily low <i className="legend-dot legend-dot--high" />Daily high</span>
      <span>{formatGoldSilverCopper(rawMin)} – {formatGoldSilverCopper(rawMax)}</span>
    </div>
  </div>;
}

function formatGoldAxis(copper: number) {
  const gold = copper / 10_000;
  if (gold >= 1_000) return `${(gold / 1_000).toLocaleString("en-US", { maximumFractionDigits: 1 })}k g`;
  if (gold >= 1) return `${gold.toLocaleString("en-US", { maximumFractionDigits: gold < 10 ? 1 : 0 })} g`;
  const silver = copper / 100;
  if (silver >= 1) return `${silver.toLocaleString("en-US", { maximumFractionDigits: 0 })} s`;
  return `${Math.round(copper)} c`;
}

function formatGoldSilverCopper(copper: number) {
  const wholeCopper = Math.max(0, Math.round(copper));
  const gold = Math.floor(wholeCopper / 10_000);
  const silver = Math.floor((wholeCopper % 10_000) / 100);
  const remainingCopper = wholeCopper % 100;
  return [gold > 0 ? `${gold.toLocaleString("en-US")}g` : "", silver > 0 || gold > 0 ? `${silver}s` : "", `${remainingCopper}c`]
    .filter(Boolean)
    .join(" ");
}

function formatShortDate(day: string) {
  return new Intl.DateTimeFormat("en-US", { month: "short", day: "numeric" }).format(new Date(`${day}T12:00:00`));
}

function formatFullDate(day: string) {
  return new Intl.DateTimeFormat("en-US", { weekday: "short", month: "short", day: "numeric", year: "numeric" })
    .format(new Date(`${day}T12:00:00`));
}
