You are given a task to integrate an existing React component in the codebase

The codebase should support:
- shadcn project structure
- Tailwind CSS
- Typescript

If it doesn't, provide instructions on how to setup project via shadcn CLI, install Tailwind or Typescript.

Determine the default path for components and styles.
If default path for components is not /components/ui, provide instructions on why it's important to create this folder
Copy-paste this component to /components/ui folder:
```tsx
tanstack-charts-hierarchy-tree.tsx
import {
  type ChartPoint,
  defineChart,
  dot,
  link,
  text,
} from "@tanstack/charts";
import { treeLayout } from "@tanstack/charts/hierarchy/tree";
import { motion } from "@tanstack/charts/motion";
import { tooltip } from "@tanstack/charts/tooltip";
import { Chart } from "@tanstack/react-charts/core";
import { useMemo } from "react";

import { scaleLinear } from "d3-scale";
import { Network } from "lucide-react";

import {
  Card,
  CardContent,
  CardDescription,
  CardFooter,
  CardHeader,
  CardTitle,
} from "@/components/ui/card";

interface TreeRawDatum {
  name: string;
}

const motionRenderer = motion({
  initial: "always",
  transition: { type: "spring", stiffness: 170, damping: 18, mass: 1 },
});

function generateDemoData(): TreeRawDatum[] {
  return [
    { name: "Root" },
    { name: "Root.Analytics" },
    { name: "Root.Analytics.Cluster" },
    { name: "Root.Analytics.Graph" },
    { name: "Root.Visualization" },
    { name: "Root.Visualization.Axis" },
    { name: "Root.Visualization.Scale" },
  ];
}

function shadcnTooltipContent<TDatum>(points: readonly ChartPoint<TDatum>[]) {
  if (points.length === 0) return { title: "", rows: [] };
  const p = points[0];
  const d = p.datum as any;
  if (!d) return { title: "", rows: [] };
  if ("internal" in d) {
    return {
      title: d.data?.name ?? d.name,
      rows: [
        {
          label: "Node Type",
          value: d.internal ? "Group Node" : "Leaf Node",
          color: "var(--chart-1)",
        },
      ],
    };
  }
  return {
    title: "Hierarchy Edge",
    rows: [
      {
        label: "Link Path",
        value: `${d.sourceNode?.data?.name ?? "Node"} → ${d.targetNode?.data?.name ?? "Node"}`,
        color: "var(--foreground)",
      },
    ],
  };
}

export function HierarchyTree() {
  const rawData = useMemo(() => generateDemoData(), []);

  const layout = useMemo(() => {
    return treeLayout(rawData, {
      path: "name",
      delimiter: ".",
    });
  }, [rawData]);

  const definition = useMemo(
    () =>
      defineChart(
        {
          renderer: motionRenderer,
          marks: [
            link(layout.links, {
              id: "hierarchy-links",
              x1: "x1",
              y1: "y1",
              x2: "x2",
              y2: "y2",
              key: "id",
              stroke: "var(--border)",
              strokeOpacity: 0.8,
              strokeWidth: 1.5,
            }),
            dot(layout.nodes, {
              id: "hierarchy-nodes",
              x: "x",
              y: "y",
              key: "id",
              fill: "var(--chart-1)",
              r: 4,
            }),
            text(layout.nodes, {
              id: "hierarchy-labels",
              x: "x",
              y: "y",
              text: (n: any) => {
                const parts = (n.data?.name || n.name || "").split(".");
                return parts[parts.length - 1];
              },
              key: "id",
              fill: "var(--foreground)",
              fontSize: 10,
              anchor: (n: any) => (n.internal ? "end" : "start"),
              dx: (n: any) => (n.internal ? -6 : 6),
            }),
          ],
          scales: {
            x: { scale: scaleLinear },
            y: { scale: scaleLinear },
          },
          guides: false,
          margin: { top: 22, right: 90, bottom: 22, left: 60 },
          theme: {
            foreground: "var(--muted-foreground)",
            grid: "transparent",
            background: "transparent",
          },
        },
        {
          focus: "group-x",
          tooltip: {
            use: tooltip,
            className:
              "font-sans shadow-none rounded-md bg-popover text-popover-foreground border p-2 text-xs",
            anchor: "group-center",
            placement: "auto",
            content: (points) => shadcnTooltipContent(points),
          },
        },
      ),
    [layout],
  );

  return (
    <Card className="w-full max-w-xl">
      <CardHeader>
        <CardTitle>Tidy Hierarchy Tree</CardTitle>
        <CardDescription>
          Tree layout algorithm mapping hierarchical package namespace
          dependencies
        </CardDescription>
      </CardHeader>
      <CardContent>
        <div className="h-[250px] w-full">
          <Chart
            definition={definition}
            renderer={motionRenderer}
            height={250}
            ariaLabel="Tidy Hierarchy Tree Chart"
          />
        </div>
      </CardContent>
      <CardFooter className="flex-col items-start gap-2 text-sm">
        <div className="flex items-center gap-2 leading-none font-medium">
          Tidy node distribution prevents label overlap across branches{" "}
          <Network className="h-4 w-4 text-emerald-500" />
        </div>
        <div className="text-muted-foreground leading-none">
          Nodes positioned proportionally according to tree hierarchy level and
          parent relationships
        </div>
      </CardFooter>
    </Card>
  );
}

export default HierarchyTree;


demo.tsx
import HierarchyTree from "@/components/ui/tanstack-charts-hierarchy-tree";

export default function HierarchyTreeDemo() {
  return (
    <div className="flex w-full items-center justify-center p-8">
      <HierarchyTree />
    </div>
  );
}

```

Copy-paste these files for dependencies:
```tsx
shadcn/card
import * as React from "react"

import { cn } from "@/lib/utils"

const Card = React.forwardRef<
  HTMLDivElement,
  React.HTMLAttributes<HTMLDivElement>
>(({ className, ...props }, ref) => (
  <div
    ref={ref}
    className={cn(
      "rounded-lg border bg-card text-card-foreground shadow-sm",
      className,
    )}
    {...props}
  />
))
Card.displayName = "Card"

const CardHeader = React.forwardRef<
  HTMLDivElement,
  React.HTMLAttributes<HTMLDivElement>
>(({ className, ...props }, ref) => (
  <div
    ref={ref}
    className={cn("flex flex-col space-y-1.5 p-6", className)}
    {...props}
  />
))
CardHeader.displayName = "CardHeader"

const CardTitle = React.forwardRef<
  HTMLParagraphElement,
  React.HTMLAttributes<HTMLHeadingElement>
>(({ className, ...props }, ref) => (
  <h3
    ref={ref}
    className={cn(
      "text-2xl font-semibold leading-none tracking-tight",
      className,
    )}
    {...props}
  />
))
CardTitle.displayName = "CardTitle"

const CardDescription = React.forwardRef<
  HTMLParagraphElement,
  React.HTMLAttributes<HTMLParagraphElement>
>(({ className, ...props }, ref) => (
  <p
    ref={ref}
    className={cn("text-sm text-muted-foreground", className)}
    {...props}
  />
))
CardDescription.displayName = "CardDescription"

const CardContent = React.forwardRef<
  HTMLDivElement,
  React.HTMLAttributes<HTMLDivElement>
>(({ className, ...props }, ref) => (
  <div ref={ref} className={cn("p-6 pt-0", className)} {...props} />
))
CardContent.displayName = "CardContent"

const CardFooter = React.forwardRef<
  HTMLDivElement,
  React.HTMLAttributes<HTMLDivElement>
>(({ className, ...props }, ref) => (
  <div
    ref={ref}
    className={cn("flex items-center p-6 pt-0", className)}
    {...props}
  />
))
CardFooter.displayName = "CardFooter"

export { Card, CardHeader, CardFooter, CardTitle, CardDescription, CardContent }

```

Install NPM dependencies:
```bash
d3-scale, lucide-react, @tanstack/charts, @tanstack/react-charts
```

Implementation Guidelines
1. Analyze the component structure and identify all required dependencies
2. Review the component's argumens and state
3. Identify any required context providers or hooks and install them
4. Questions to Ask
- What data/props will be passed to this component?
- Are there any specific state management requirements?
- Are there any required assets (images, icons, etc.)?
- What is the expected responsive behavior?
- What is the best place to use this component in the app?

Steps to integrate
0. Copy paste all the code above in the correct directories
1. Install external dependencies
2. Fill image assets with Unsplash stock images you know exist
3. Use lucide-react icons for svgs or logos if component requires them
