import type { Metadata, Viewport } from "next";
import { Inter } from "next/font/google";
import { assetPath, SITE } from "@/lib/site";
import "./globals.css";

const inter = Inter({
  subsets: ["latin", "latin-ext"],
  display: "swap",
  variable: "--font-inter",
});

export const metadata: Metadata = {
  title: `${SITE.name} — ${SITE.tagline}`,
  description: SITE.description,
  applicationName: SITE.name,
  icons: {
    icon: assetPath("/favicon.ico"),
    apple: assetPath("/apple-touch-icon.png"),
  },
  openGraph: {
    title: `${SITE.name} — ${SITE.tagline}`,
    description: SITE.description,
    type: "website",
    locale: "pl_PL",
    siteName: SITE.name,
    images: [
      {
        url: assetPath("/assets/astra-client-hero.webp"),
        alt: SITE.name,
      },
    ],
  },
};

export const viewport: Viewport = {
  themeColor: "#0f1011",
};

export default function RootLayout({
  children,
}: Readonly<{
  children: React.ReactNode;
}>) {
  return (
    <html lang="pl" className={inter.variable}>
      <body>{children}</body>
    </html>
  );
}
