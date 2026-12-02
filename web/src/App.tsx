import { useEffect, useState } from "react";
import { fetchNavigation, type SectionGrant } from "./access";
import { LocaleProvider, useLocale } from "./i18n/LocaleProvider";
import { resolveRoute, routeAllowed, visibleSections } from "./navigation";
import { AccessDeniedPage } from "./pages/AccessDeniedPage";
import { CataloguePage } from "./pages/CataloguePage";
import { AreaPlaceholder } from "./pages/AreaPlaceholder";
import { NewOrderPage } from "./pages/NewOrderPage";
import { OrderDetailPage } from "./pages/OrderDetailPage";
import { OrdersPage } from "./pages/OrdersPage";
import { RolesPage } from "./pages/RolesPage";
import { SignInPage } from "./pages/SignInPage";
import { StockPage, type StockScreen } from "./pages/StockPage";
import { UsersPage } from "./pages/UsersPage";
import { useRoute } from "./router";
import { fetchSession, type ShellUser } from "./session";
import { AppShell } from "./shell/AppShell";

/** Resolves the current route to a screen, honouring the session's grants. */
function CurrentScreen({ grants }: { grants: SectionGrant[] }) {
  const { path } = useRoute();
  const { t } = useLocale();
  const route = resolveRoute(path);

  // US6: a directly requested route outside the grants shows access-denied,
  // never the section's content.
  if (!routeAllowed(route, grants)) return <AccessDeniedPage deniedRoute={route} />;

  if (route.item?.id === "orders") {
    const canManage = grants.some((g) => g.id === "production" && g.manage);
    return <OrdersPage canManage={canManage} />;
  }
  if (route.item?.id === "order-new") {
    const canManage = grants.some((g) => g.id === "production" && g.manage);
    return canManage ? <NewOrderPage /> : <AccessDeniedPage deniedRoute={route} />;
  }
  if (route.item?.id === "order-detail") {
    const canManage = grants.some((g) => g.id === "production" && g.manage);
    return <OrderDetailPage canManage={canManage} />;
  }
  if (route.item?.id === "articles") {
    const canManage = grants.some((g) => g.id === "production" && g.manage);
    return <CataloguePage canManage={canManage} />;
  }
  if (
    route.item?.id === "materials" ||
    route.item?.id === "movements" ||
    route.item?.id === "stockLevels"
  ) {
    const screen: StockScreen =
      route.item.id === "materials"
        ? "materials"
        : route.item.id === "movements"
          ? "movements"
          : "levels";
    const canManage = grants.some((g) => g.id === "stock" && g.manage);
    return (
      <StockPage
        screen={screen}
        canManage={canManage}
      />
    );
  }
  if (route.item?.id === "users") return <UsersPage />;
  if (route.item?.id === "roles") return <RolesPage />;
  if (route.item) {
    return (
      <AreaPlaceholder
        title={t(route.item.labelKey)}
        detail={t("notAvailableDetail")}
      />
    );
  }
  return (
    <AreaPlaceholder title={t("notAvailable")} detail={t("notAvailableDetail")} />
  );
}

type SessionState =
  | { status: "loading" }
  | { status: "signed-out"; failed: boolean }
  | { status: "signed-in"; user: ShellUser; grants: SectionGrant[] };

/** The identity provider returns a failed sign-in to the app with an error flag. */
function signInFailed(search: string): boolean {
  return new URLSearchParams(search).has("error");
}

function SessionCheck() {
  const { t } = useLocale();
  return (
    <div className="splash" data-testid="session-check">
      <p>{t("checkingSession")}</p>
    </div>
  );
}

/**
 * The application root. Ask the API who we are and what they may see: with a
 * session the shell renders only the granted sections, and a requested route
 * outside the grants gets the access-denied state (US5/US6).
 */
export function App() {
  const [state, setState] = useState<SessionState>({ status: "loading" });

  useEffect(() => {
    let active = true;
    Promise.all([fetchSession(), fetchNavigation()])
      .then(([user, grants]) => {
        if (!active) return;
        setState(
          user
            ? { status: "signed-in", user, grants }
            : { status: "signed-out", failed: signInFailed(window.location.search) },
        );
      })
      .catch(() => {
        if (!active) return;
        setState({ status: "signed-out", failed: signInFailed(window.location.search) });
      });
    return () => {
      active = false;
    };
  }, []);

  return (
    <LocaleProvider>
      {state.status === "loading" ? <SessionCheck /> : null}
      {state.status === "signed-out" ? <SignInPage failed={state.failed} /> : null}
      {state.status === "signed-in" ? (
        <AppShell user={state.user} sections={visibleSections(state.grants)}>
          <CurrentScreen grants={state.grants} />
        </AppShell>
      ) : null}
    </LocaleProvider>
  );
}
