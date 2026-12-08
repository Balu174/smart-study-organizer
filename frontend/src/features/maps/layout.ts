import type { MapEdge, MapNode } from '@/lib/api/knowledge';

export interface Placed { node: MapNode; x: number; y: number }
export const NODE_W = 200;
export const NODE_H = 84;
const GAP_X = 64;
const GAP_Y = 20;

/**
 * Layered layout: a topic sits one column to the right of its furthest prerequisite (longest path), so
 * prerequisites always read left of what builds on them. Small and dependency-free.
 */
export function layered(nodes: MapNode[], edges: MapEdge[]): { placed: Placed[]; width: number; height: number } {
  const ids = new Set(nodes.map((n) => n.id));
  const pre = new Map<string, string[]>();
  for (const e of edges) {
    if (ids.has(e.from) && ids.has(e.to)) pre.set(e.to, [...(pre.get(e.to) ?? []), e.from]);
  }
  const level = new Map<string, number>();
  const ordered = [...nodes].sort((a, b) => (a.order ?? 0) - (b.order ?? 0));
  for (const n of ordered) {
    const ps = pre.get(n.id) ?? [];
    level.set(n.id, ps.length === 0 ? 0 : Math.max(...ps.map((p) => (level.get(p) ?? 0) + 1)));
  }
  const columns = new Map<number, MapNode[]>();
  for (const n of ordered) {
    const l = level.get(n.id) ?? 0;
    columns.set(l, [...(columns.get(l) ?? []), n]);
  }
  const placed: Placed[] = [];
  let rows = 0;
  for (const [l, col] of columns) {
    col.forEach((node, i) => placed.push({ node, x: l * (NODE_W + GAP_X), y: i * (NODE_H + GAP_Y) }));
    rows = Math.max(rows, col.length);
  }
  return { placed, width: columns.size * (NODE_W + GAP_X) - GAP_X, height: rows * (NODE_H + GAP_Y) - GAP_Y };
}
