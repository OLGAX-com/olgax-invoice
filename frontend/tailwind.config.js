/** @type {import('tailwindcss').Config} */
export default {
  content: ["./index.html", "./src/**/*.{js,ts,jsx,tsx}"],
  theme: {
    extend: {
      colors: {
        primary: "var(--color-primary)",
        primaryHover: "var(--color-primary-hover)",
        accent: "var(--color-accent)",
        accentHover: "var(--color-accent-hover)",
        sidebar: "var(--color-sidebar)",
        link: "var(--color-link)",
        canvas: "var(--color-canvas)",
        surface: "var(--color-surface)",
        border: "var(--color-border)",
        text: "var(--color-text)",
        muted: "var(--color-text-muted)",
        disabled: "var(--color-disabled)",
        activeSurface: "var(--color-active-surface)",
        success: {
          DEFAULT: "var(--color-success)",
          tint: "var(--color-success-tint)",
        },
        warning: {
          DEFAULT: "var(--color-warning)",
          tint: "var(--color-warning-tint)",
        },
        error: {
          DEFAULT: "var(--color-error)",
          tint: "var(--color-error-tint)",
        },
      },
      fontFamily: {
        sans: ["Inter", "system-ui", "sans-serif"],
      },
      borderRadius: {
        card: "12px",
        input: "8px",
      },
      spacing: {
        sidebar: "232px",
        control: "45px",
      },
    },
  },
  plugins: [],
};
