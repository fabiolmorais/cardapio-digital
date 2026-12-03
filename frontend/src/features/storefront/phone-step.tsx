"use client";

import { ChevronLeft } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useId, useState } from "react";
import { formatPhone, PHONE_MASKED_LENGTH } from "@/lib/masks";
import { deliveryPage } from "@/messages/delivery.pt-BR";
import { cn } from "cn";
import { confirmCode, requestCode } from "./storefront-api";

const t = deliveryPage.phone;

const field =
  "h-13 w-full rounded-2xl border border-(--mesa-stroke) bg-(--mesa-glass) px-4 text-base text-(--mesa-fg) outline-none placeholder:text-(--mesa-muted) focus-visible:ring-3 focus-visible:ring-(--brand)";
const primary =
  "flex h-14 w-full items-center justify-center rounded-2xl bg-(--brand) font-semibold text-white focus-visible:ring-3 focus-visible:ring-(--brand-text) focus-visible:ring-offset-2 focus-visible:ring-offset-(--mesa-bg) focus-visible:outline-none disabled:opacity-70";
const link =
  "rounded text-sm font-semibold text-(--brand-text) focus-visible:ring-3 focus-visible:ring-(--brand) focus-visible:outline-none disabled:opacity-60";

/**
 * "Quem vai pedir?" (ADR 0016, seção 3): o nome e o celular, e depois o código de 6 números que o
 * restaurante manda. Confirmado, o celular fica identificado por 90 dias e volta para a sacola.
 * O "Confirmar pelo WhatsApp" (sem digitar código) chega com o WhatsApp de verdade, na D1.4.
 */
export function PhoneStep({ slug, next }: { slug: string; next: string }) {
  const router = useRouter();
  const id = useId();
  const [name, setName] = useState("");
  const [phone, setPhone] = useState("");
  const [code, setCode] = useState("");
  const [step, setStep] = useState<"phone" | "code">("phone");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function sendCode(event?: React.FormEvent) {
    event?.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await requestCode(slug, phone, name.trim());
      setCode("");
      setStep("code");
    } catch (e) {
      setError((e as Error).message);
    }
    setBusy(false);
  }

  async function confirm(event: React.FormEvent) {
    event.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await confirmCode(slug, phone, code);
      router.replace(next);
    } catch (e) {
      setError((e as Error).message);
      setBusy(false);
    }
  }

  return (
    <>
      <header className="flex items-center gap-3">
        <Link
          href={next}
          aria-label={deliveryPage.bag.back}
          className="flex size-11 items-center justify-center rounded-full border border-(--mesa-stroke) bg-(--mesa-glass) focus-visible:ring-3 focus-visible:ring-(--brand) focus-visible:outline-none"
        >
          <ChevronLeft aria-hidden className="size-5" />
        </Link>
        <h1 className="text-2xl font-bold tracking-tight">{step === "phone" ? t.title : t.codeTitle}</h1>
      </header>

      {step === "phone" ? (
        <form onSubmit={sendCode} className="flex flex-col gap-4">
          <p className="text-(--mesa-muted)">{t.text}</p>
          <label htmlFor={`${id}name`} className="-mb-2 text-sm font-semibold">
            {t.name}
          </label>
          <input
            id={`${id}name`}
            value={name}
            onChange={(event) => setName(event.target.value)}
            maxLength={40}
            required
            autoComplete="given-name"
            placeholder={t.namePlaceholder}
            className={field}
          />
          <label htmlFor={`${id}phone`} className="-mb-2 text-sm font-semibold">
            {t.phone}
          </label>
          <input
            id={`${id}phone`}
            value={phone}
            onChange={(event) => setPhone(formatPhone(event.target.value))}
            maxLength={PHONE_MASKED_LENGTH}
            minLength={PHONE_MASKED_LENGTH}
            required
            type="tel"
            inputMode="tel"
            autoComplete="tel-national"
            placeholder="(11) 98765-4321"
            className={field}
          />
          {error && (
            <p role="alert" className="text-sm font-medium text-(--mesa-danger)">
              {error}
            </p>
          )}
          <button type="submit" disabled={busy} className={primary}>
            {busy ? t.sending : t.send}
          </button>
          <p className="text-xs text-(--mesa-muted)">{t.privacy}</p>
        </form>
      ) : (
        <form onSubmit={confirm} className="flex flex-col gap-4">
          <p className="text-(--mesa-muted)">{t.codeText(phone)}</p>
          <label htmlFor={`${id}code`} className="-mb-2 text-sm font-semibold">
            {t.code}
          </label>
          <input
            id={`${id}code`}
            value={code}
            onChange={(event) => setCode(event.target.value.replace(/\D/g, "").slice(0, 6))}
            required
            pattern="\d{6}"
            inputMode="numeric"
            autoComplete="one-time-code"
            autoFocus
            placeholder="000000"
            className={cn(field, "text-center text-2xl tracking-[0.5em]")}
          />
          {error && (
            <p role="alert" className="text-sm font-medium text-(--mesa-danger)">
              {error}
            </p>
          )}
          <button type="submit" disabled={busy || code.length !== 6} className={primary}>
            {busy ? t.confirming : t.confirm}
          </button>
          <div className="flex justify-between gap-4">
            <button type="button" onClick={() => setStep("phone")} className={link}>
              {t.otherNumber}
            </button>
            <button type="button" onClick={() => sendCode()} disabled={busy} className={link}>
              {t.resend}
            </button>
          </div>
        </form>
      )}
    </>
  );
}
