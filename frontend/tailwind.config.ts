import type { Config } from "tailwindcss";

const config: Config = {
  darkMode: "class",
  content: [
    "./src/pages/**/*.{js,ts,jsx,tsx,mdx}",
    "./src/components/**/*.{js,ts,jsx,tsx,mdx}",
    "./src/app/**/*.{js,ts,jsx,tsx,mdx}",
  ],
  theme: {
    extend: {
      fontFamily: {
        sans: ["var(--font-inter)", "Inter", "system-ui", "sans-serif"],
        mono: ["var(--font-jetbrains-mono)", "JetBrains Mono", "monospace"],
      },
      colors: {
        canvas: "var(--bg-canvas)",
        "on-canvas": "var(--fg-canvas)",
        surface: "var(--bg-surface)",
        "on-surface": "var(--fg-surface)",
        "surface-subtle": "var(--bg-surface-subtle)",
        "on-surface-subtle": "var(--fg-surface-subtle)",
        "surface-muted": "var(--bg-surface-muted)",
        "on-surface-muted": "var(--fg-surface-muted)",
        primary: {
          DEFAULT: "var(--primary)",
          foreground: "var(--on-primary)",
          container: "var(--primary-container)",
          "on-container": "var(--on-primary-container)",
        },
        secondary: {
          DEFAULT: "var(--secondary)",
          foreground: "var(--on-secondary)",
        },
        muted: "var(--muted)",
        "low-risk": "var(--low-risk)",
        outline: {
          DEFAULT: "var(--outline)",
          strong: "var(--outline-strong)",
        },
        success: {
          DEFAULT: "var(--success)",
          foreground: "var(--on-success)",
          container: "var(--success-container)",
          "on-container": "var(--on-success-container)",
        },
        warning: {
          DEFAULT: "var(--warning)",
          foreground: "var(--on-warning)",
          container: "var(--warning-container)",
          "on-container": "var(--on-warning-container)",
        },
        error: {
          DEFAULT: "var(--error)",
          foreground: "var(--on-error)",
          container: "var(--error-container)",
          "on-container": "var(--on-error-container)",
        },
      },
      borderRadius: {
        sm: "6px",
        DEFAULT: "8px",
        md: "12px",
        lg: "16px",
        xl: "20px",
      },
      boxShadow: {
        elevated:
          "0 1px 3px rgba(15, 23, 42, 0.04), 0 8px 24px rgba(15, 23, 42, 0.06)",
      },
    },
  },
  plugins: [],
};

export default config;
