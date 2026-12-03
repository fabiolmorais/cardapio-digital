"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Copy, MessageCircle } from "lucide-react";
import { useId, useState } from "react";
import { Button } from "@/components/ui/button";
import { formatPhone } from "@/lib/masks";
import { messages } from "@/messages/pt-BR";
import { fetchWhatsApp, updateWhatsAppAutoReply, WHATSAPP_KEY, type WhatsApp } from "./delivery-api";

const t = messages.deliverySettings.whatsapp;
/** O mesmo limite do back. */
const REPLY_MAX = 600;

/**
 * Gestão · Delivery · WhatsApp do restaurante (ADR 0016, seção 11, etapa D1.4): o número conectado,
 * a resposta automática e os links para divulgar. A conexão pela Meta (Embedded Signup) chega com a
 * publicação; por enquanto o botão explica o caminho e fica desligado.
 *
 * Fica dentro do formulário do delivery, mas salva à parte (botões, não outro formulário).
 */
export function WhatsAppSettings() {
  const whatsapp = useQuery({ queryKey: WHATSAPP_KEY, queryFn: fetchWhatsApp });

  if (whatsapp.isPending) return <p className="text-sm text-muted-foreground">{t.loading}</p>;
  if (whatsapp.isError) {
    return (
      <p role="alert" className="text-sm text-destructive">
        {t.loadError}
      </p>
    );
  }
  return (
    <>
      <Connection whatsapp={whatsapp.data} />
      <AutoReply whatsapp={whatsapp.data} />
      <Share whatsapp={whatsapp.data} />
    </>
  );
}

function Connection({ whatsapp }: { whatsapp: WhatsApp }) {
  const id = useId();
  if (whatsapp.connected && whatsapp.displayPhone) {
    return (
      <div className="flex flex-col gap-1">
        <p className="flex items-center gap-2 font-semibold">
          <MessageCircle aria-hidden className="size-4 text-success" />
          {t.connected(formatPhone(whatsapp.displayPhone))}
        </p>
        <p className="text-sm text-muted-foreground">{t.connectedHint}</p>
      </div>
    );
  }
  return (
    <div className="flex flex-col gap-3">
      <p className="font-semibold">{t.notConnected}</p>
      <p className="text-sm text-muted-foreground">{t.notConnectedText}</p>
      <ol className="list-decimal space-y-1 pl-5 text-sm">
        {t.steps.map((step) => (
          <li key={step}>{step}</li>
        ))}
      </ol>
      <div className="flex flex-col gap-1">
        <Button type="button" className="h-11 self-start" disabled aria-describedby={`${id}soon`}>
          {t.connect}
        </Button>
        <span id={`${id}soon`} className="text-xs text-muted-foreground">
          {t.connectSoon}
        </span>
      </div>
    </div>
  );
}

function AutoReply({ whatsapp }: { whatsapp: WhatsApp }) {
  const id = useId();
  const queryClient = useQueryClient();
  const [on, setOn] = useState(whatsapp.autoReply);
  const [text, setText] = useState(whatsapp.replyText);
  // Voltar ao padrão manda o texto vazio; o back devolve o padrão com o nome do restaurante.
  const [restore, setRestore] = useState(false);
  const [saved, setSaved] = useState(false);
  const save = useMutation({
    mutationFn: () => updateWhatsAppAutoReply(on, restore ? null : text),
    onSuccess: (data) => {
      queryClient.setQueryData(WHATSAPP_KEY, data);
      setOn(data.autoReply);
      setText(data.replyText);
      setRestore(false);
      setSaved(true);
    },
  });

  return (
    <div role="group" aria-labelledby={`${id}title`} className="flex flex-col gap-3 border-t border-border pt-4">
      <h3 id={`${id}title`} className="font-semibold">
        {t.autoReply.title}
      </h3>
      <label className="flex items-start gap-4">
        <span className="flex flex-1 flex-col gap-0.5">
          <span className="font-medium">{t.autoReply.toggle}</span>
          <span className="text-sm text-muted-foreground">{t.autoReply.toggleHint}</span>
        </span>
        <input
          type="checkbox"
          role="switch"
          checked={on}
          onChange={(event) => {
            setSaved(false);
            setOn(event.target.checked);
          }}
          className="mt-1 size-5 shrink-0 accent-primary"
        />
      </label>
      <label htmlFor={`${id}text`} className="text-sm font-medium">
        {t.autoReply.text}
      </label>
      <textarea
        id={`${id}text`}
        value={text}
        onChange={(event) => {
          setSaved(false);
          setRestore(false);
          setText(event.target.value);
        }}
        maxLength={REPLY_MAX}
        rows={5}
        aria-describedby={`${id}hint`}
        className="min-h-32 rounded-xl border border-input bg-transparent px-4 py-3 text-base outline-none focus-visible:border-ring focus-visible:ring-3 focus-visible:ring-ring/50 dark:bg-input/30"
      />
      <span id={`${id}hint`} className="text-sm text-muted-foreground">
        {t.autoReply.textHint} {t.autoReply.count(text.length, REPLY_MAX)}
      </span>
      {save.isError && (
        <p role="alert" className="text-sm text-destructive">
          {save.error.message}
        </p>
      )}
      {saved && (
        <p role="status" className="text-sm text-success">
          {t.autoReply.saved}
        </p>
      )}
      <div className="flex flex-wrap gap-2">
        <Button type="button" className="h-11" disabled={save.isPending} onClick={() => save.mutate()}>
          {save.isPending ? t.autoReply.saving : t.autoReply.save}
        </Button>
        {whatsapp.customText && !restore && (
          <Button
            type="button"
            variant="ghost"
            className="h-11"
            onClick={() => {
              setSaved(false);
              setRestore(true);
              setText("");
            }}
          >
            {t.autoReply.restore}
          </Button>
        )}
      </div>
    </div>
  );
}

function Share({ whatsapp }: { whatsapp: WhatsApp }) {
  const [copied, setCopied] = useState(false);
  const links = [
    ...(whatsapp.chatLink ? [{ label: t.share.chat, hint: t.share.chatHint, url: whatsapp.chatLink }] : []),
    { label: t.share.menu, hint: t.share.menuHint, url: whatsapp.menuLink },
  ];

  async function copy(url: string) {
    await navigator.clipboard?.writeText(url).catch(() => undefined);
    setCopied(true);
  }

  return (
    <div className="flex flex-col gap-3 border-t border-border pt-4">
      <h3 className="font-semibold">{t.share.title}</h3>
      <p className="text-sm text-muted-foreground">{t.share.text}</p>
      <ul className="flex flex-col gap-3">
        {links.map((link) => (
          <li key={link.url} className="flex flex-col gap-1">
            <span className="text-sm font-medium">{link.label}</span>
            <div className="flex items-center gap-2">
              <code className="min-w-0 flex-1 rounded-lg bg-muted px-3 py-2.5 text-sm break-all">{link.url}</code>
              <Button
                type="button"
                variant="outline"
                size="icon"
                className="size-11 shrink-0"
                aria-label={t.share.copy(link.label)}
                onClick={() => copy(link.url)}
              >
                <Copy aria-hidden />
              </Button>
            </div>
            <span className="text-xs text-muted-foreground">{link.hint}</span>
          </li>
        ))}
      </ul>
      {copied && (
        <p role="status" className="text-sm text-success">
          {t.share.copied}
        </p>
      )}
    </div>
  );
}
