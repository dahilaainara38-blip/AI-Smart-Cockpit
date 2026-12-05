# Design: AI 智能座舱

The locked system. Every Hallmark run reads this first and pages share it. Change it on purpose; the file is the rule.

## System
- Genre: atmospheric
- Shape of the first page: app screen
- Theme: Lumen
- Axes: dark/roman-serif/warm · posture: restrained

## Tokens
`frontend/src/styles/tokens.css` is the source of truth. The roles:

```css
:root {
  --color-paper: oklch(12.5% 0.027 290);
  --color-paper-2: oklch(16% 0.03 290);
  --color-paper-3: oklch(20% 0.032 290);
  --color-ink: oklch(96% 0.01 300);
  --color-ink-2: oklch(85% 0.017 298);
  --color-muted: oklch(69% 0.026 295);
  --color-rule: oklch(27% 0.034 290);
  --color-rule-2: oklch(36% 0.04 292);
  --color-accent: oklch(80% 0.15 62);
  --color-accent-2: oklch(72% 0.15 12);
  --color-accent-ink: oklch(14% 0.028 290);
  --color-live: oklch(80% 0.13 155);
  --color-focus: oklch(80% 0.15 62);
  --font-display: "Instrument Serif", "Songti SC", ui-serif, Georgia, serif;
  --font-body: "Geist", "PingFang SC", ui-sans-serif, system-ui, sans-serif;
  --font-outlier: "Geist Mono", ui-monospace, monospace;
  --radius-card: 12px;
  --radius-pill: 999px;
  --rule-hair: 1px;
  --shadow-card: 0 28px 64px -30px oklch(4% 0.02 290 / 0.8);
}
```

The spacing scale, the type scale, the easings and the durations live in
`tokens.css`.

## Controls
- Primary: brass fill · pill radius · 44px high
- Secondary: hairline outline or quiet surface · same radius and height
- Focus: instant 2px brass outline with 2px offset
- Disabled: reduced opacity, muted ink, muted fill and not-allowed cursor

## Motion
- Character: calm. One state transition at a time; transforms and opacity only.
- Under reduced motion, content and control states appear immediately.

## Exports
`frontend/src/styles/tokens.css` in this project. Tailwind, DTCG or shadcn
blocks are added here on request.
