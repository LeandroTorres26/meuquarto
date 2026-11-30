import { TriangleAlert } from "lucide-react";
import type { ReactNode } from "react";

export function AlertBox({ children }: { children: ReactNode }) {
  return (
    <div className="alert" role="alert">
      <TriangleAlert className="icon" aria-hidden="true" />
      <span>{children}</span>
    </div>
  );
}
