import './globals.css'

export const metadata = {
  title: 'Orbit AI — Tu espacio de inteligencia',
  description: 'Piensa, crea, aprende y explora con Orbit AI.',
  applicationName: 'Orbit AI',
  themeColor: '#f4f6f2',
  icons: {
    icon: '/orbit-icon.svg',
    shortcut: '/orbit-icon.svg',
    apple: '/orbit-icon.svg'
  }
}

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="es"><head><meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover" /></head>
      <body>{children}</body>
    </html>
  )
}
