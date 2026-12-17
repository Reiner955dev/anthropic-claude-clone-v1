import './globals.css'

export const metadata = {
  title: 'Orbit AI — Tu espacio de inteligencia',
  description: 'Piensa, crea, aprende y explora con Orbit AI.',
  applicationName: 'Orbit AI',
  themeColor: '#f8f8f6'
}

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="es">
      <body>{children}</body>
    </html>
  )
}
