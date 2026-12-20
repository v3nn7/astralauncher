"use client";

import { useState } from "react";
import { Check, Copy } from "lucide-react";
import { useLanguage } from "@/components/LanguageProvider";

export function CopyServerButton({ address }: { address: string }) {
  const { t } = useLanguage();
  const [copied, setCopied] = useState(false);

  async function handleCopy() {
    try {
      await navigator.clipboard.writeText(address);
      setCopied(true);
      window.setTimeout(() => setCopied(false), 2000);
    } catch {
      setCopied(false);
    }
  }

  return (
    <button type="button" className="server-ip-btn" onClick={handleCopy}>
      <code>{address}</code>
      {copied ? (
        <>
          <Check size={16} color="#5ee27f" />
          <span>{t.banners.copied}</span>
        </>
      ) : (
        <>
          <Copy size={16} />
          <span>{t.banners.copyIp}</span>
        </>
      )}
    </button>
  );
}
