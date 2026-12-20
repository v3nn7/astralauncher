import { LandingPage } from "@/components/LandingPage";
import { LanguageProvider } from "@/components/LanguageProvider";

export default function HomePage() {
  return (
    <LanguageProvider>
      <LandingPage />
    </LanguageProvider>
  );
}
