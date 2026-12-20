import type { Metadata, Viewport } from "next";
import { Inter } from "next/font/google";
import { DEFAULT_LANG, TRANSLATIONS } from "@/lib/i18n";
import { assetPath, SITE } from "@/lib/site";
import "./globals.css";

const inter = Inter({
  subsets: ["latin", "latin-ext"],
  display: "swap",
  variable: "--font-inter",
});

const defaultMeta = TRANSLATIONS[DEFAULT_LANG].meta;

export const metadata: Metadata = {
  title: defaultMeta.title,
  description: defaultMeta.description,
  applicationName: SITE.name,
  icons: {
    icon: assetPath("/favicon.ico"),
    apple: assetPath("/apple-touch-icon.png"),
  },
  openGraph: {
    title: defaultMeta.title,
    description: defaultMeta.description,
    type: "website",
    locale: "en_US",
    alternateLocale: ["pl_PL"],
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
    <html lang="en" className={inter.variable}>
      <body>{children}</body>
    </html>
  );
}
