"use client";

import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useId, useRef, useState } from "react";
import { Button } from "@/components/ui/button";
import { Dialog, DialogClose, DialogContent, DialogDescription, DialogTitle } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { messages } from "@/messages/pt-BR";
import { cn } from "cn";
import { DELIVERY_BOARD_KEY, refuseDeliveryOrder, type DeliveryBoardOrder } from "./delivery-api";

const t = messages.panel.delivery.refuseDialog;
/** O mesmo limite do back. */
const MAX_REASON = 200;

/**
 * "Recusar o pedido" (desenho): o motivo num toque, que vira a mensagem para o cliente, e a
 * mensagem pode ser ajustada ("Acabou o salmão por hoje."). Sem mensagem, não recusa.
 */
export function RefuseDeliveryDialog({ order, onClose }: { order: DeliveryBoardOrder | null; onClose: () => void }) {
  return (
    <Dialog open={order !== null} onOpenChange={(open) => !open && onClose()}>
      <DialogContent
        showCloseButton={false}
        className="max-h-[calc(100dvh-2rem)] gap-[18px] overflow-y-auto rounded-3xl border border-border bg-card p-6 ring-0 sm:max-w-[520px]"
      >
        {order && <Body key={order.id} order={order} onDone={onClose} />}
      </DialogContent>
    </Dialog>
  );
}

function Body({ order, onDone }: { order: DeliveryBoardOrder; onDone: () => void }) {
  const id = useId();
  const queryClient = useQueryClient();
  const input = useRef<HTMLInputElement>(null);
  const [reason, setReason] = useState("");
  const [chosen, setChosen] = useState<string | null>(null);
  const refuse = useMutation({
    mutationFn: () => refuseDeliveryOrder(order.id, reason.trim()),
    onSuccess: onDone,
    onSettled: () => queryClient.invalidateQueries({ queryKey: DELIVERY_BOARD_KEY }),
  });

  function choose(option: string) {
    setChosen(option);
    // "Outro motivo" deixa a mensagem para a equipe escrever.
    setReason(option === t.other ? "" : option);
    input.current?.focus();
  }

  return (
    <>
      <div className="flex flex-col gap-1.5">
        <DialogTitle className="text-xl font-semibold tracking-tight">{t.title(order.number)}</DialogTitle>
        <DialogDescription className="text-sm">{t.text(order.customerName)}</DialogDescription>
      </div>
      <div role="group" aria-label={t.reason} className="flex flex-wrap gap-2">
        {[...t.reasons, t.other].map((option) => (
          <button
            key={option}
            type="button"
            aria-pressed={chosen === option}
            onClick={() => choose(option)}
            className={cn(
              "h-11 rounded-full border border-input bg-muted px-4 text-sm focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:outline-none",
              chosen === option && "border-transparent bg-foreground font-semibold text-background",
            )}
          >
            {option}
          </button>
        ))}
      </div>
      <label htmlFor={`${id}reason`} className="flex flex-col gap-1.5">
        <span className="text-sm text-muted-foreground">{t.message}</span>
        <Input
          id={`${id}reason`}
          ref={input}
          value={reason}
          maxLength={MAX_REASON}
          onChange={(event) => setReason(event.target.value)}
          className="h-11 rounded-xl"
        />
      </label>
      {refuse.error && (
        <p role="alert" className="text-sm text-destructive">
          {refuse.error.message}
        </p>
      )}
      <div className="flex justify-end gap-2">
        <DialogClose render={<Button variant="ghost" className="h-11" />}>{t.back}</DialogClose>
        <Button
          variant="destructive"
          className="h-11"
          disabled={!reason.trim() || refuse.isPending}
          onClick={() => refuse.mutate()}
        >
          {refuse.isPending ? t.refusing : t.confirm}
        </Button>
      </div>
    </>
  );
}
