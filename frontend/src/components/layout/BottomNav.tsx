"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { CalendarDays, Clock, Layers, Sun } from "lucide-react";

export const NAV_ITEMS = [
  { href: "/", label: "Hoje", icon: Sun },
  { href: "/calendar", label: "Calendário", icon: CalendarDays },
  { href: "/plans", label: "Plano", icon: Layers },
  { href: "/history", label: "Histórico", icon: Clock },
] as const;

export function BottomNav() {
  const pathname = usePathname();

  return (
    <nav
      aria-label="Navegação inferior"
      className="lg:hidden fixed bottom-0 inset-x-0 z-40 bg-surface/95 backdrop-blur border-t border-outline safe-bottom-nav"
    >
      <div className="grid grid-cols-4 h-16 max-w-lg mx-auto px-2">
        {NAV_ITEMS.map(({ href, label, icon: Icon }) => {
          const isActive =
            href === "/" ? pathname === "/" : pathname?.startsWith(href);

          return (
            <Link
              key={href}
              href={href}
              aria-current={isActive ? "page" : undefined}
              className={`flex flex-col items-center justify-center gap-1 rounded-md text-[11px] font-medium focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-primary transition-colors duration-100 ${
                isActive ? "text-primary" : "text-muted hover:text-on-surface"
              }`}
            >
              <span
                className={`flex items-center justify-center w-10 h-7 rounded-full transition-colors duration-100 ${
                  isActive
                    ? "bg-primary-container text-primary-on-container"
                    : ""
                }`}
              >
                <Icon className="w-5 h-5" aria-hidden="true" />
              </span>
              <span>{label}</span>
            </Link>
          );
        })}
      </div>
    </nav>
  );
}
