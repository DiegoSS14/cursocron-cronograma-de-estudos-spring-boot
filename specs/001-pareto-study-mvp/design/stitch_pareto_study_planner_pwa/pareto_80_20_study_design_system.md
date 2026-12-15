---
name: "Pareto 80/20 Study Workspace"
description: "Crisp, dual-mode (light & dark) productivity design system inspired by Linear, Notion, and modern fintech dashboards for high-focus public exam preparation."
---

## Overview

A focused, calm, high-craft productivity workspace built for public exam candidates (concursos públicos) applying the Pareto 80/20 methodology. Inspired by Linear, Notion, and modern fintech dashboards, the interface eliminates visual noise and makes high-impact study priorities unmistakable at a glance.

The visual hierarchy deliberately separates the **80/20 Core** (high-contrast, deep indigo accents, crisp elevation) from **Low-Risk Secondary** subjects (muted cool slate, compact rows, subordinate framing). Every number—question counts, percentages, and cycle days—is rendered with tabular alignment so progress is scannable in milliseconds on mobile with one thumb or across a structured desktop workspace.

## Colors

Dual-mode palette supporting **Light Mode** (warm off-white `#F8FAFC` canvas, pure white `#FFFFFF` cards, 1px `#E2E8F0` slate hairlines) and **Dark Mode** (deep slate `#0B1120` canvas, `#111827` cards, `#1E293B` hairlines, luminous `#818CF8` indigo accent). Mode-agnostic semantic status colors (`success`, `warning`, `error`) maintain consistent meaning across both themes.

```yaml
colors:
  success: "#10B981"
  on-success: "#054232"
  warning: "#F59E0B"
  on-warning: "#451A03"
  error: "#DC2626"
  on-error: "#FFFFFF"
  light:
    background: "#F8FAFC"
    on-background: "#0F172A"
    surface: "#FFFFFF"
    on-surface: "#0F172A"
    surface-subtle: "#F1F5F9"
    on-surface-subtle: "#475569"
    surface-muted: "#F8FAFC"
    on-surface-muted: "#64748B"
    primary: "#4F46E5"
    on-primary: "#FFFFFF"
    primary-container: "#EEF2FF"
    on-primary-container: "#312E81"
    secondary: "#0F172A"
    on-secondary: "#FFFFFF"
    muted: "#64748B"
    low-risk: "#94A3B8"
    outline: "#E2E8F0"
    outline-strong: "#CBD5E1"
    success-container: "#ECFDF5"
    on-success-container: "#065F46"
    warning-container: "#FFFBEB"
    on-warning-container: "#92400E"
    error-container: "#FEF2F2"
    on-error-container: "#991B1B"
  dark:
    background: "#0B1120"
    on-background: "#F8FAFC"
    surface: "#111827"
    on-surface: "#F1F5F9"
    surface-subtle: "#1E293B"
    on-surface-subtle: "#CBD5E1"
    surface-muted: "#0F172A"
    on-surface-muted: "#94A3B8"
    primary: "#818CF8"
    on-primary: "#0F172A"
    primary-container: "#1E1B4B"
    on-primary-container: "#E0E7FF"
    secondary: "#F1F5F9"
    on-secondary: "#0F172A"
    muted: "#94A3B8"
    low-risk: "#64748B"
    outline: "#1E293B"
    outline-strong: "#334155"
    success-container: "#064E3B"
    on-success-container: "#A7F3D0"
    warning-container: "#451A03"
    on-warning-container: "#FDE68A"
    error-container: "#450A0A"
    on-error-container: "#FECACA"
```

## Typography

**Inter** is used across all display, headline, body, and label roles for its crisp geometric proportions, generous x-height, and clean `tabular-nums` support. **JetBrains Mono** is available for compact cycle codes or technical identifiers where monospace alignment helps.

All question counters, percentages, KPIs, and calendar dates must apply `tabular-nums` (`font-variant-numeric: tabular-nums`) so numbers never jitter when updated.

```yaml
typography:
  display-lg:
    fontFamily: "Inter"
    fontSize: 36px
    fontWeight: 700
    lineHeight: 42px
    letterSpacing: -0.75px
  display-lg-mobile:
    fontFamily: "Inter"
    fontSize: 28px
    fontWeight: 700
    lineHeight: 34px
    letterSpacing: -0.5px
  headline-lg:
    fontFamily: "Inter"
    fontSize: 24px
    fontWeight: 600
    lineHeight: 32px
    letterSpacing: -0.4px
  headline-md:
    fontFamily: "Inter"
    fontSize: 18px
    fontWeight: 600
    lineHeight: 26px
    letterSpacing: -0.25px
  title-md:
    fontFamily: "Inter"
    fontSize: 16px
    fontWeight: 600
    lineHeight: 24px
    letterSpacing: -0.15px
  body-md:
    fontFamily: "Inter"
    fontSize: 14px
    fontWeight: 400
    lineHeight: 21px
    letterSpacing: 0px
  body-sm:
    fontFamily: "Inter"
    fontSize: 13px
    fontWeight: 400
    lineHeight: 19px
    letterSpacing: 0px
  label-lg:
    fontFamily: "Inter"
    fontSize: 14px
    fontWeight: 500
    lineHeight: 20px
    letterSpacing: 0px
  label-md:
    fontFamily: "Inter"
    fontSize: 12px
    fontWeight: 500
    lineHeight: 16px
    letterSpacing: 0.1px
  label-sm:
    fontFamily: "Inter"
    fontSize: 11px
    fontWeight: 600
    lineHeight: 14px
    letterSpacing: 0.25px
  mono-sm:
    fontFamily: "JetBrains Mono"
    fontSize: 12px
    fontWeight: 500
    lineHeight: 16px
    letterSpacing: 0px
```

## Layout & Spacing

Mobile-first single-column card layout (`390px` viewport) with a fixed bottom navigation bar (`64px` height + safe area) for one-thumb operation. On desktop (`1280px`+), the layout expands into a persistent left navigation sidebar (`240px` fixed width) paired with a structured multi-column workspace (`max-w-[1200px]`).

A strict `4px` / `8px` spacing grid governs all padding, gaps, and margins.

```yaml
spacing:
  gutter-xs: 4px
  gutter-sm: 8px
  gutter-md: 12px
  gutter-lg: 16px
  gutter-xl: 24px
  section: 32px
  page-margin: 16px
  page-margin-desktop: 32px
```

## Elevation & Depth

Flat, tactile clarity. Cards sit on `#FFFFFF` over `#F8FAFC` separated by crisp `1px solid #E2E8F0` borders rather than heavy drop shadows. Only floating modals, bottom sheets, and the primary Hero Action Card use a subtle, diffused ambient shadow (`0 1px 3px rgba(15, 23, 42, 0.04), 0 8px 24px rgba(15, 23, 42, 0.06)`) to establish z-axis priority without visual heaviness.

## Shapes

Modern, restrained geometry. Cards and containers use `12px` (`md`) or `16px` (`lg`) corners; interactive buttons, inputs, and segmented controls use `8px` (`DEFAULT`); status pills and filter chips use `9999px` (`full`).

```yaml
rounded:
  sm: 6px
  DEFAULT: 8px
  md: 12px
  lg: 16px
  xl: 20px
  full: 9999px
```

## Motion & Micro-interaction

Snappy, purposeful transitions. Interactive hover/active states respond within `100ms`, progress bars ease smoothly over `250ms`, and modal/sheet entrances decelerate cleanly over `200ms`. Nothing loops or bounces.

```yaml
motion:
  state-change:
    duration: 100ms
    delay: 0ms
    timingFunction: ease-out
  surface-enter:
    duration: 200ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0, 0, 1)
  surface-exit:
    duration: 150ms
    delay: 0ms
    timingFunction: cubic-bezier(0.3, 0, 1, 1)
```

## Voice & Content Strategy

- **Tone of voice:** Direct, encouraging, analytical, and calm. Speaks Brazilian Portuguese (`pt-BR`) naturally, tailored to serious public exam preparation ("Concluir Sessão de Hoje", "Bloco Principal 80/20", "Média de Acertos").
- **Capitalisation:** Sentence case for headings, labels, and actions; title case only for proper exam/subject names ("Banco do Brasil — Cesgranrio").
- **Numbers & Units:** Brazilian decimal comma for percentages (`40,4%`, `78,5%`) and dot for thousands (`1.200 questões`), always with `tabular-nums`.
- **Do's and Don'ts:**
  - **Do** visually subordinate the Secondary ("Baixo Risco") block using muted slate tones and compact rows.
  - **Do** keep primary actions labeled with clear verbs ("Concluir Sessão de Hoje", "Registrar Estudo").
  - **Don't** use decorative gradients, neon glows, or heavy drop shadows.
  - **Don't** use emojis as icons; use Material Symbols Outlined consistently.

## Components

Component implementations live as individual HTML sticker sheet files in
`components/`. Each file contains the canonical, styled HTML components with
`<!-- COMPONENT: name -->` comment markers. Read each file before use.

- **Badge** → `@components/badge.html` — `badge-numeric`, `badge-dot`
- **Button** → `@components/button.html` — `button-primary`, `button-icon`, `button-with-icon`
- **Card** → `@components/card.html` — `card-elevated`, `card-action`, `card-interactive`, `card-interactive-2`
- **Modal** → `@components/modal.html` — `modal-standard`, `modal-alert`, `modal-drawer`
- **Typography** → `@components/typography.html` — `typography-display`, `typography-body`, `typography-label`
