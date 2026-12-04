"use client";

import {
  Beer,
  Bike,
  BellRing,
  BookOpen,
  Building2,
  ChartColumn,
  ChefHat,
  ChevronLeft,
  CreditCard,
  Flame,
  LayoutGrid,
  LogOut,
  Menu,
  Palette,
  Printer,
  QrCode,
  Receipt,
  ShieldCheck,
  ShoppingBag,
  Smartphone,
  Star,
  Tv,
  Users,
  UtensilsCrossed,
  X,
  type LucideIcon,
} from "lucide-react";
import { useQuery } from "@tanstack/react-query";
import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { Suspense, useEffect, useState, type ReactNode } from "react";
import { Button } from "@/components/ui/button";
import { useMe } from "@/features/account/use-me";
import { useDeliveryBoard } from "@/features/delivery/use-delivery-board";
import { fetchLiveFloor } from "@/features/live/live-api";
import { useLiveCount } from "@/features/live/use-live-count";
import { LIVE_FLOOR_KEY } from "@/features/live/use-live-floor";
import { useReportContext } from "@/features/reports/reports-api";
import { SubscriptionBanner } from "@/features/subscription/subscription-banner";
import { UnitSwitcher } from "@/features/units/unit-switcher";
import { canManageTeam, type Role } from "@/features/team/team-rules";
import { useLogout } from "@/lib/auth/use-logout";
import { useRequiredSession } from "@/lib/auth/use-required-session";
import { initials } from "@/lib/initials";
import { messages } from "@/messages/pt-BR";
import { cn } from "cn";

const t = messages.admin;

/** O item do menu; `roles`: só para esses papéis (sem a lista, para todos). */
/**
 * `children`: as telas de dentro (os relatórios), embaixo do item, sempre à vista; `unitsOnly`: só
 * para quem tem a comparação entre unidades (o back decide).
 */
type Item = {
  href: string;
  label: string;
  icon: LucideIcon;
  roles?: readonly Role[];
  children?: { href: string; label: string; unitsOnly?: boolean }[];
};

const MANAGERS = ["OWNER", "MANAGER"] as const;
const MANAGERS_AND_STAFF = ["OWNER", "MANAGER", "STAFF"] as const;

const LIVE: Item[] = [
  { href: "/painel", label: t.nav.panel, icon: BellRing },
  { href: "/painel/mesas", label: t.nav.floorLive, icon: LayoutGrid, roles: [...MANAGERS_AND_STAFF] },
  { href: "/painel/comandas", label: t.nav.openTabs, icon: Receipt, roles: [...MANAGERS_AND_STAFF] },
  { href: "/painel/balcao", label: t.nav.counter, icon: Beer, roles: [...MANAGERS_AND_STAFF] },
  { href: "/painel/delivery", label: t.nav.deliveryBoard, icon: ShoppingBag, roles: [...MANAGERS_AND_STAFF] },
  { href: "/painel/avaliacoes", label: t.nav.ratings, icon: Star, roles: MANAGERS },
];

/**
 * As telas de tela cheia, cada uma para quem a usa: o Modo TV o dono ou o gerente liga na TV; a
 * cozinha e a impressão ficam com a cozinha (e o balcão); os passadores são garçons do churrasco.
 */
const SCREENS: Item[] = [
  { href: "/painel/tv", label: t.nav.tv, icon: Tv, roles: MANAGERS },
  { href: "/painel/cozinha", label: t.nav.kitchen, icon: ChefHat, roles: [...MANAGERS, "KITCHEN"] },
  { href: "/painel/passadores", label: t.nav.passagem, icon: Flame, roles: [...MANAGERS, "STAFF"] },
  { href: "/painel/impressao", label: t.nav.printing, icon: Printer, roles: [...MANAGERS, "KITCHEN"] },
  { href: "/painel/instalar", label: t.nav.install, icon: Smartphone },
];

/** A gestão do restaurante: só para o dono e o gerente. */
const MANAGEMENT: Item[] = [
  { href: "/admin/mesas", label: t.nav.floor, icon: QrCode },
  { href: "/admin/cardapio", label: t.nav.menu, icon: BookOpen },
  { href: "/admin/rodizios", label: t.nav.rodizios, icon: UtensilsCrossed },
  { href: "/admin/marca", label: t.nav.brand, icon: Palette },
  { href: "/admin/presenca", label: t.nav.presence, icon: ShieldCheck },
  { href: "/admin/delivery", label: t.nav.delivery, icon: Bike },
  { href: "/admin/equipe", label: t.nav.team, icon: Users },
  {
    href: "/admin/relatorios",
    label: t.nav.reports,
    icon: ChartColumn,
    children: [
      { href: "/admin/relatorios", label: t.nav.reportsOverview },
      { href: "/admin/relatorios/vendas", label: t.nav.reportsSales },
      { href: "/admin/relatorios/cardapio", label: t.nav.reportsMenu },
      { href: "/admin/relatorios/cozinha", label: t.nav.reportsKitchen },
      { href: "/admin/relatorios/equipe", label: t.nav.reportsTeam },
      { href: "/admin/relatorios/mesas", label: t.nav.reportsTables },
      { href: "/admin/relatorios/celular-e-rodizio", label: t.nav.reportsPhone },
      { href: "/admin/relatorios/unidades", label: t.nav.reportsUnits, unitsOnly: true },
      { href: "/admin/relatorios/resumo", label: t.nav.reportsSummary },
    ],
  },
  { href: "/admin/comandas", label: t.nav.tabs, icon: Receipt },
  // As unidades da empresa (RF31): só o dono.
  { href: "/admin/unidades", label: t.nav.units, icon: Building2, roles: ["OWNER"] },
  { href: "/admin/assinatura", label: t.nav.subscription, icon: CreditCard },
];

/**
 * A moldura do painel e da gestão (desenho 7.1): o menu à esquerda (no celular, em cima, rolando
 * para o lado), com o "Ao vivo", as telas e, para o dono e o gerente, a gestão; embaixo, quem está
 * logado e o "Sair". Confirma a sessão (sem ela, manda para /entrar). A tela de dentro é sempre
 * renderizada e mostra o próprio "carregando" até a sessão chegar.
 */
export function AdminShell({ children }: { children: ReactNode }) {
  const { status, session } = useRequiredSession();
  const { leaving, logout } = useLogout();

  const establishment = status === "authenticated" ? session.establishment : null;
  const role = establishment?.role as Role | undefined;
  // No celular, o menu fica recolhido atrás do botão (hambúrguer); no computador, sempre aberto.
  const [open, setOpen] = useState(false);
  const close = () => setOpen(false);
  // O entregador não usa o painel (D3.1): as telas da equipe dariam 403. Vai para o app dele.
  const router = useRouter();
  const courier = role === "COURIER";
  useEffect(() => {
    if (courier) router.replace("/entregador/inicio");
  }, [courier, router]);
  if (courier) return <p className="p-8 text-muted-foreground">{messages.courier.loading}</p>;

  return (
    <div className="flex min-h-dvh flex-col md:flex-row">
      <aside
        aria-label={t.menuLabel}
        className="flex shrink-0 flex-col gap-4 border-b border-border bg-card px-4 py-4 md:sticky md:top-0 md:h-dvh md:w-64 md:overflow-y-auto md:border-r md:border-b-0 md:py-6"
      >
        <div className="flex items-center gap-3 px-2">
          <Suspense fallback={null}>
            <BackButton />
          </Suspense>
          <UnitSwitcher current={establishment} subtitle={t.staffPanel} />
          <Button
            variant="ghost"
            size="icon-lg"
            className="size-11 md:hidden"
            aria-label={t.openMenu}
            aria-expanded={open}
            aria-controls="menu-do-painel"
            onClick={() => setOpen((v) => !v)}
          >
            {open ? <X aria-hidden className="size-6" /> : <Menu aria-hidden className="size-6" />}
          </Button>
        </div>
        <div id="menu-do-painel" className={cn("flex-1 flex-col gap-4 md:flex", open ? "flex" : "hidden")}>
          {/* O endereço só existe quando a página abre (rotas como /admin/cardapio/produtos/[id]):
            o menu espera por ele num Suspense, já desenhado, só sem o item aceso. */}
          <Suspense fallback={<ShellNav pathname={null} role={role} onNavigate={close} />}>
            <ActiveShellNav role={role} onNavigate={close} />
          </Suspense>
          <div className="flex flex-wrap items-center gap-3 border-t border-border px-2 pt-4 md:mt-auto">
            {session && (
              <>
                <span
                  aria-hidden
                  className="flex size-9 shrink-0 items-center justify-center rounded-full bg-secondary text-xs font-bold"
                >
                  {initials(session.userName)}
                </span>
                <span className="flex min-w-0 flex-1 flex-col">
                  <span className="truncate text-sm font-semibold">{session.userName}</span>
                  <span className="text-sm text-muted-foreground">
                    {messages.panel.roleLabel}: {messages.panel.roles[session.establishment.role]}
                  </span>
                </span>
              </>
            )}
            <Button
              variant="ghost"
              className="h-11 shrink-0 gap-2 px-3 md:w-full md:justify-start"
              onClick={logout}
              disabled={leaving}
            >
              <LogOut aria-hidden />
              {t.logout}
            </Button>
          </div>
        </div>
      </aside>
      <main className="min-w-0 flex-1">
        <SubscriptionBanner className="mx-4 mt-4 sm:mx-7" />
        {children}
      </main>
    </div>
  );
}

/** A primeira tela com a moldura que esta página abriu: dela para trás, o histórico já não é do app. */
let entryPath: string | null = null;

/**
 * Voltar, no celular, nas telas do menu (/painel/mesas, /admin/cardapio…): o app da equipe abre
 * sem a barra do navegador, e o iPhone não tem o voltar do sistema. As telas de detalhe (o prato,
 * a comanda) já têm o próprio voltar, para a lista. Volta pelo histórico só depois de navegar
 * dentro do app; aberta direto (pelo ícone, por um aviso ou por um link), vai para o "Ao vivo".
 */
function BackButton() {
  const pathname = usePathname();
  const router = useRouter();
  useEffect(() => {
    entryPath ??= pathname;
  }, [pathname]);
  if (pathname?.split("/").filter(Boolean).length !== 2) return null;

  function back() {
    if (entryPath !== null && pathname !== entryPath) router.back();
    else router.push("/painel");
  }

  return (
    <Button variant="outline" size="icon-lg" className="size-11 shrink-0 md:hidden" aria-label={t.back} onClick={back}>
      <ChevronLeft aria-hidden className="size-6" />
    </Button>
  );
}

function ActiveShellNav({ role, onNavigate }: { role: Role | undefined; onNavigate: () => void }) {
  return <ShellNav pathname={usePathname()} role={role} onNavigate={onNavigate} />;
}

/** "/painel" acende só nele mesmo (as telas de /painel/… têm item próprio). */
function isActive(pathname: string | null, href: string) {
  if (pathname === null) return false;
  // "/painel" e "/admin/relatorios" acendem só neles mesmos: as telas de dentro têm item próprio.
  if (href === "/painel" || href === "/admin/relatorios") return pathname === href;
  return pathname === href || pathname.startsWith(`${href}/`);
}

/**
 * A tela "Unidades" dos relatórios (REL-80) aparece para o dono com duas unidades ou mais, quando o
 * contexto dos relatórios diz que a comparação existe (Enterprise e dono de todas).
 */
function useUnitComparison(role: Role | undefined) {
  const me = useMe(role === "OWNER");
  const many = role === "OWNER" && (me.data?.establishments.length ?? 0) >= 2;
  const context = useReportContext(many);
  return many && context.data?.unitComparison === true;
}

/**
 * "Balcão" aparece só quando o restaurante tem um balcão cadastrado (ADR 0015). Usa a mesma consulta
 * do mapa ao vivo, que o tempo real já mantém em dia.
 */
function useHasCounter(role: Role | undefined) {
  const floor = useQuery({
    queryKey: LIVE_FLOOR_KEY,
    queryFn: fetchLiveFloor,
    enabled: role !== undefined && role !== "KITCHEN",
  });
  return floor.data?.tables.some((table) => table.kind === "COUNTER") === true;
}

/**
 * "Delivery" aparece só com o delivery ligado (ADR 0016), com o número de pedidos esperando o
 * aceite. Usa a mesma consulta do painel Delivery, que o tempo real mantém em dia.
 */
function useDeliveryWaiting(role: Role | undefined) {
  const { board } = useDeliveryBoard(role !== undefined && role !== "KITCHEN");
  return {
    enabled: board.data?.enabled === true,
    waiting: board.data?.orders.filter((order) => order.status === "RECEIVED").length ?? 0,
  };
}

function ShellNav({
  pathname,
  role,
  onNavigate,
}: {
  pathname: string | null;
  role: Role | undefined;
  onNavigate: () => void;
}) {
  const counter = useHasCounter(role);
  const delivery = useDeliveryWaiting(role);
  const allowed = (item: Item) =>
    (!item.roles || (role !== undefined && item.roles.includes(role))) &&
    (item.href !== "/painel/balcao" || counter) &&
    (item.href !== "/painel/delivery" || delivery.enabled);
  const live = useLiveCount(role);
  const units = useUnitComparison(role);
  const groups: { label: string | null; items: Item[] }[] = [
    { label: null, items: LIVE.filter(allowed) },
    { label: t.screens, items: SCREENS.filter(allowed) },
    ...(role && canManageTeam(role) ? [{ label: t.management, items: MANAGEMENT.filter(allowed) }] : []),
  ];
  return (
    <nav aria-label={t.navigation} className="flex flex-col gap-1">
      {groups.map(({ label, items }) => (
        <div key={label ?? "live"} className="flex flex-col gap-1">
          {label && (
            <span className="px-3 pt-4 pb-1.5 text-[11px] font-semibold tracking-[.4px] text-muted-foreground uppercase">
              {label}
            </span>
          )}
          {items.map(({ href, label: text, icon: Icon, children }) => {
            const active = !children && isActive(pathname, href);
            const inside = !!children && pathname !== null && pathname.startsWith(href);
            const link = (
              <Link
                key={href}
                href={href}
                onClick={onNavigate}
                aria-current={active ? "page" : undefined}
                className={cn(
                  "flex h-11 shrink-0 items-center gap-3 rounded-xl px-3 text-sm font-medium text-muted-foreground transition-colors hover:bg-muted hover:text-foreground focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:outline-none",
                  active && "bg-secondary text-foreground",
                  inside && "text-foreground",
                )}
              >
                <Icon aria-hidden className="size-4" />
                {text}
                {href === "/painel" && live > 0 && (
                  <span
                    aria-label={t.nav.liveCount(live)}
                    className="ml-auto flex h-5.5 min-w-5.5 items-center justify-center rounded-full bg-primary px-1.5 text-xs font-bold text-primary-foreground"
                  >
                    {live}
                  </span>
                )}
                {href === "/painel/delivery" && delivery.waiting > 0 && (
                  <span
                    aria-label={t.nav.deliveryCount(delivery.waiting)}
                    className="ml-auto flex h-5.5 min-w-5.5 items-center justify-center rounded-full bg-primary px-1.5 text-xs font-bold text-primary-foreground"
                  >
                    {delivery.waiting}
                  </span>
                )}
              </Link>
            );
            if (!children) return link;
            return (
              <div key={href} className="flex flex-col gap-1">
                {link}
                <div role="group" aria-label={text} className="ml-5 flex flex-col gap-0.5 border-l border-input pl-2">
                  {children
                    .filter((child) => !child.unitsOnly || units)
                    .map((child) => {
                      const on = isActive(pathname, child.href);
                      return (
                        <Link
                          key={child.href}
                          href={child.href}
                          onClick={onNavigate}
                          aria-current={on ? "page" : undefined}
                          aria-label={t.nav.within(text, child.label)}
                          className={cn(
                            "flex h-10 shrink-0 items-center rounded-lg px-3 text-sm font-medium text-muted-foreground transition-colors hover:bg-muted hover:text-foreground focus-visible:ring-3 focus-visible:ring-ring/50 focus-visible:outline-none",
                            on && "bg-secondary text-foreground",
                          )}
                        >
                          {child.label}
                        </Link>
                      );
                    })}
                </div>
              </div>
            );
          })}
        </div>
      ))}
    </nav>
  );
}
