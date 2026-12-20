/** @type {import('tailwindcss').Config} */
export default {
  darkMode: 'class',
  content: ['./index.html', './src/**/*.{ts,tsx}'],
  theme: {
    extend: {
      colors: {
        brand: {
          DEFAULT: '#2563EB',
          secondary: '#7C3AED',
          light: '#EEF2FF',
          dark: '#1E3A8A',
        },
        navy: {
          bg: '#0A1124',
          surface: '#111B36',
          card: '#1B2A4E',
          outline: '#33446E',
        },
        accent: {
          gold: '#F59E0B',
          goldLight: '#FEF3C7',
          cyan: '#06B6D4',
          purple: '#8B5CF6',
        },
        telecom: {
          mtn: '#FFCC00',
          airtel: '#E60000',
          glo: '#28A745',
          '9mobile': '#006A4E',
        },
      },
      fontFamily: {
        sans: ['"Plus Jakarta Sans"', 'system-ui', 'sans-serif'],
        mono: ['"JetBrains Mono"', 'ui-monospace', 'monospace'],
      },
    },
  },
  plugins: [],
};
