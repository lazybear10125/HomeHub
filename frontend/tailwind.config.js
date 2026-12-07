/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{js,jsx}'],
  theme: {
    extend: {
      colors: {
        ocean: {
          primary: '#007d9c',
          'primary-strong': '#164e63',
          'primary-soft': '#67e8f9',
          accent: '#0891b2',
          surface: '#f0fbfd',
          'surface-muted': '#d4f3f8',
          text: '#0d1117',
          border: '#0e2d3d',
        },
        semantic: {
          success: '#16A34A',
          warning: '#D97706',
          danger: '#DC2626',
        },
        brand: {
          50: '#f0fbfd',
          100: '#d4f3f8',
          500: '#0891b2',
          600: '#007d9c',
          700: '#164e63',
        },
      },
      transitionDuration: {
        fast: '120ms',
        normal: '180ms',
        slow: '260ms',
      },
    },
  },
  plugins: [],
};
