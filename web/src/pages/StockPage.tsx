import { useEffect, useRef, useState, type FormEvent } from "react";
import {
  ApiFailure,
  httpStockApi,
  type StockApi,
  type StockLevel,
  type StockMaterial,
  type StockMaterialKind,
  type StockMovement,
  type StockMovementPage,
  type StockMovementType,
} from "../api";
import { useLocale } from "../i18n/LocaleProvider";
import { Link } from "../router";
import { Dialog } from "../shell/Dialog";

export type StockScreen = "materials" | "movements" | "levels";

type Props = {
  screen: StockScreen;
  api?: StockApi;
  canManage?: boolean;
};

const MATERIAL_FILTER_KEY = "loomline.stock.material-filter";
const MOVEMENT_FILTER_KEY = "loomline.stock.movement-filter";
const LEVEL_FILTER_KEY = "loomline.stock.level-filter";
const PAGE_SIZE = 50;
const LOCATIONS = ["MAIN", "SECONDARY"];
const MATERIAL_KINDS: StockMaterialKind[] = ["THREAD", "SUPPLY", "FABRIC"];
const UNITS = ["kg", "m", "pcs"];

type MaterialFilter = { q: string; kind: StockMaterialKind | "" };
type MovementFilter = {
  materialCode: string;
  cursors: Array<string | null>;
  pageIndex: number;
};
type MaterialValues = {
  code: string;
  label: string;
  kind: StockMaterialKind | "";
  unit: string;
  supplierRef: string;
};
type MovementValues = {
  materialCode: string;
  locationCode: string;
  type: StockMovementType;
  quantity: string;
  reason: string;
};
type MaterialAction = {
  material: StockMaterial;
  kind: "deactivate" | "delete";
};

const EMPTY_MATERIAL: MaterialValues = {
  code: "",
  label: "",
  kind: "",
  unit: "",
  supplierRef: "",
};
const EMPTY_MOVEMENT: MovementValues = {
  materialCode: "",
  locationCode: "MAIN",
  type: "RECEIPT",
  quantity: "",
  reason: "",
};

function readStorage(key: string): string {
  try {
    return window.sessionStorage.getItem(key) ?? "";
  } catch {
    return "";
  }
}

function formatQuantity(quantity: number, locale: string, unit = ""): string {
  const formatted = new Intl.NumberFormat(locale, {
    maximumFractionDigits: 3,
  }).format(quantity);
  return unit ? `${formatted} ${unit}` : formatted;
}

function displayError(error: unknown, fallback: string): string {
  return error instanceof ApiFailure ? error.message : fallback;
}

function movementTypeKey(type: StockMovementType): string {
  return {
    RECEIPT: "stock.receipt",
    ISSUE: "stock.issue",
    ADJUSTMENT: "stock.adjustment",
  }[type];
}

function FieldError({ id, message }: { id: string; message?: string }) {
  return message ? (
    <p className="field-error" id={`${id}-error`} role="alert">
      {message}
    </p>
  ) : null;
}

function MovementTable({
  movements,
  materials,
  locale,
}: {
  movements: StockMovement[];
  materials: StockMaterial[];
  locale: string;
}) {
  const { t } = useLocale();
  const unitFor = (code: string) =>
    materials.find((material) => material.code === code)?.unit ?? "";

  return (
    <div className="stock-table-wrap">
      <table className="orders-table">
        <caption className="visually-hidden">{t("stock.movementsTitle")}</caption>
        <thead>
          <tr>
            <th>{t("stock.material")}</th>
            <th>{t("stock.location")}</th>
            <th>{t("stock.movementType")}</th>
            <th>{t("stock.quantity")}</th>
            <th>{t("stock.date")}</th>
            <th>{t("stock.reason")}</th>
          </tr>
        </thead>
        <tbody>
          {movements.map((movement) => (
            <tr key={movement.id} data-testid={`stock-movement-${movement.id}`}>
              <td>
                <span className="font-mono font-bold">{movement.materialCode}</span>
              </td>
              <td>{movement.locationCode}</td>
              <td>{t(movementTypeKey(movement.type))}</td>
              <td>{formatQuantity(movement.quantity, locale, unitFor(movement.materialCode))}</td>
              <td>
                {new Intl.DateTimeFormat(locale, {
                  dateStyle: "medium",
                  timeStyle: "short",
                }).format(new Date(movement.createdAt))}
              </td>
              <td>{movement.reason ?? "—"}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

function MaterialsScreen({
  api,
  canManage,
}: {
  api: StockApi;
  canManage: boolean;
}) {
  const { t } = useLocale();
  const [filter, setFilter] = useState<MaterialFilter>(() => {
    try {
      const saved = JSON.parse(readStorage(MATERIAL_FILTER_KEY)) as {
        q?: unknown;
        kind?: unknown;
      };
      return {
        q: typeof saved.q === "string" ? saved.q : "",
        kind:
          typeof saved.kind === "string" &&
          MATERIAL_KINDS.includes(saved.kind as StockMaterialKind)
            ? (saved.kind as StockMaterialKind)
            : "",
      };
    } catch {
      return { q: "", kind: "" };
    }
  });
  const [query, setQuery] = useState(filter.q);
  const [kind, setKind] = useState<StockMaterialKind | "">(filter.kind);
  const [materials, setMaterials] = useState<StockMaterial[] | null>(null);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState("");
  const [refresh, setRefresh] = useState(0);
  const [showCreate, setShowCreate] = useState(false);
  const [values, setValues] = useState<MaterialValues>(EMPTY_MATERIAL);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [formError, setFormError] = useState("");
  const [notice, setNotice] = useState("");
  const [saving, setSaving] = useState(false);
  const [actionError, setActionError] = useState("");
  const [actionBusy, setActionBusy] = useState(false);
  const [pendingAction, setPendingAction] = useState<MaterialAction | null>(null);

  useEffect(() => {
    try {
      window.sessionStorage.setItem(MATERIAL_FILTER_KEY, JSON.stringify(filter));
    } catch {
      // The filter remains available for this visit when storage is disabled.
    }
  }, [filter]);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    setLoadError("");
    api
      .listMaterials({
        q: filter.q || undefined,
        kind: filter.kind || undefined,
      })
      .then((result) => {
        if (!cancelled) setMaterials(result);
      })
      .catch((error: unknown) => {
        if (!cancelled) setLoadError(displayError(error, t("loadFailed")));
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [api, filter, refresh, t]);

  function submitSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setFilter({ q: query.trim(), kind });
  }

  function clearSearch() {
    setQuery("");
    setKind("");
    setFilter({ q: "", kind: "" });
  }

  function updateValue(field: keyof MaterialValues, value: string) {
    setValues((current) => ({ ...current, [field]: value }));
    setFieldErrors((current) => {
      if (!current[field]) return current;
      const next = { ...current };
      delete next[field];
      return next;
    });
  }

  async function createMaterial(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSaving(true);
    setFormError("");
    setFieldErrors({});
    try {
      if (!values.kind || !values.unit) {
        const missing: Record<string, string> = {};
        if (!values.kind) missing.kind = t("stock.kindRequired");
        if (!values.unit) missing.unit = t("stock.unitRequired");
        setFieldErrors(missing);
        return;
      }
      await api.createMaterial({
        code: values.code.trim(),
        label: values.label.trim(),
        kind: values.kind,
        unit: values.unit,
        supplierRef: values.supplierRef.trim() || null,
      });
      setShowCreate(false);
      setValues(EMPTY_MATERIAL);
      setNotice(t("stock.materialSaved"));
      setQuery("");
      setKind("");
      setFilter({ q: "", kind: "" });
      setRefresh((current) => current + 1);
    } catch (error) {
      if (error instanceof ApiFailure) {
        setFormError(error.message);
        setFieldErrors(error.fieldErrors);
      } else {
        setFormError(t("stock.materialSaveFailed"));
      }
    } finally {
      setSaving(false);
    }
  }

  function requestMaterialAction(material: StockMaterial, kind: MaterialAction["kind"]) {
    setNotice("");
    setActionError("");
    setPendingAction({ material, kind });
  }

  async function applyMaterialAction(action: MaterialAction) {
    setActionBusy(true);
    setActionError("");
    try {
      if (action.kind === "deactivate") {
        await api.deactivateMaterial(action.material.id);
        setNotice(t("stock.materialDeactivated"));
      } else {
        await api.deleteMaterial(action.material.id);
        setNotice(t("stock.materialDeleted"));
      }
      setRefresh((current) => current + 1);
    } catch (error) {
      setActionError(displayError(error, t("stock.lifecycleFailed")));
      if (error instanceof ApiFailure && error.code === "MATERIAL_HAS_MOVEMENTS") {
        setRefresh((current) => current + 1);
      }
    } finally {
      setActionBusy(false);
      setPendingAction(null);
    }
  }

  const hasFilter = filter.q !== "" || filter.kind !== "";

  return (
    <div className="orders-page stock-page">
      <div className="orders-page__header">
        <h1>{t("stock.materialsTitle")}</h1>
        {canManage && materials !== null && materials.length > 0 ? (
          <button
            type="button"
            className="btn btn--primary"
            onClick={() => {
              setShowCreate(true);
              setNotice("");
              setFormError("");
              setFieldErrors({});
            }}
          >
            {t("stock.newMaterial")}
          </button>
        ) : null}
      </div>

      <form className="orders-page__filters" onSubmit={submitSearch}>
        <div className="filter-group">
          <label htmlFor="stock-material-search">{t("search")}</label>
          <input
            id="stock-material-search"
            type="search"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
            placeholder={t("searchPlaceholder")}
          />
        </div>
        <div className="filter-group">
          <label htmlFor="stock-material-kind-filter">{t("stock.filterKind")}</label>
          <select
            id="stock-material-kind-filter"
            value={kind}
            onChange={(event) => setKind(event.target.value as StockMaterialKind | "")}
          >
            <option value="">{t("stock.allKinds")}</option>
            {MATERIAL_KINDS.map((value) => (
              <option key={value} value={value}>{t(`stock.kind.${value}`)}</option>
            ))}
          </select>
        </div>
        <button type="submit" className="btn btn--secondary">{t("search")}</button>
      </form>

      {notice ? <p className="notice" role="status">{notice}</p> : null}
      {actionError ? <p className="notice notice--error" role="alert">{actionError}</p> : null}
      {loadError ? <p className="notice notice--error" role="alert">{loadError}</p> : null}
      {loading ? <p className="loading">{t("loading")}</p> : null}

      {!loading && !loadError && materials?.length === 0 ? (
        <div className="empty-state" data-testid="stock-materials-empty">
          <p>{hasFilter ? t("stock.noMaterialsMatch") : t("stock.noMaterials")}</p>
          {canManage && !hasFilter ? (
            <button
              type="button"
              className="btn btn--primary"
              onClick={() => setShowCreate(true)}
            >
              {t("stock.newMaterial")}
            </button>
          ) : null}
          {hasFilter ? (
            <button type="button" className="btn btn--secondary" onClick={clearSearch}>
              {t("clearSearch")}
            </button>
          ) : null}
        </div>
      ) : null}

      {!loading && !loadError && materials && materials.length > 0 ? (
        <div className="stock-table-wrap">
          <table className="orders-table">
            <caption className="visually-hidden">{t("stock.materialsTitle")}</caption>
            <thead>
              <tr>
                <th>{t("stock.code")}</th>
                <th>{t("field.label")}</th>
                <th>{t("stock.kind")}</th>
                <th>{t("stock.unit")}</th>
                <th>{t("stock.supplierRef")}</th>
                <th>{t("stock.status")}</th>
                {canManage ? <th>{t("actions")}</th> : null}
              </tr>
            </thead>
            <tbody>
              {materials.map((material) => (
                <tr key={material.id}>
                  <td className="font-mono font-bold">{material.code}</td>
                  <td>{material.label}</td>
                  <td>{t(`stock.kind.${material.kind}`)}</td>
                  <td>{material.unit}</td>
                  <td>{material.supplierRef || "—"}</td>
                  <td>{material.active ? t("stock.active") : t("stock.inactive")}</td>
                  {canManage ? (
                    <td>
                      {material.hasMovements ? (
                        material.active ? (
                          <button
                            type="button"
                            className="btn btn--secondary"
                            disabled={actionBusy}
                            onClick={() => requestMaterialAction(material, "deactivate")}
                          >
                            {t("stock.deactivateMaterial")}
                          </button>
                        ) : "—"
                      ) : (
                        <button
                          type="button"
                          className="btn btn--secondary"
                          disabled={actionBusy}
                          onClick={() => requestMaterialAction(material, "delete")}
                        >
                          {t("delete")}
                        </button>
                      )}
                    </td>
                  ) : null}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : null}

      {showCreate && canManage ? (
        <form className="card stock-form" onSubmit={createMaterial} noValidate>
          <h2>{t("stock.newMaterial")}</h2>
          <div className="field">
            <label htmlFor="stock-material-code">{t("stock.code")}</label>
            <input
              id="stock-material-code"
              value={values.code}
              onChange={(event) => updateValue("code", event.target.value)}
              required
              aria-invalid={Boolean(fieldErrors.code)}
              aria-describedby={fieldErrors.code ? "stock-material-code-error" : undefined}
            />
            <FieldError id="stock-material-code" message={fieldErrors.code} />
          </div>
          <div className="field">
            <label htmlFor="stock-material-label">{t("field.label")}</label>
            <input
              id="stock-material-label"
              value={values.label}
              onChange={(event) => updateValue("label", event.target.value)}
              required
              aria-invalid={Boolean(fieldErrors.label)}
              aria-describedby={fieldErrors.label ? "stock-material-label-error" : undefined}
            />
            <FieldError id="stock-material-label" message={fieldErrors.label} />
          </div>
          <div className="field">
            <label htmlFor="stock-material-kind">{t("stock.kind")}</label>
            <select
              id="stock-material-kind"
              value={values.kind}
              onChange={(event) => updateValue("kind", event.target.value)}
              required
              aria-invalid={Boolean(fieldErrors.kind)}
              aria-describedby={fieldErrors.kind ? "stock-material-kind-error" : undefined}
            >
              <option value="">—</option>
              {MATERIAL_KINDS.map((value) => (
                <option key={value} value={value}>{t(`stock.kind.${value}`)}</option>
              ))}
            </select>
            <FieldError id="stock-material-kind" message={fieldErrors.kind} />
          </div>
          <div className="field">
            <label htmlFor="stock-material-unit">{t("stock.unit")}</label>
            <select
              id="stock-material-unit"
              value={values.unit}
              onChange={(event) => updateValue("unit", event.target.value)}
              required
              aria-invalid={Boolean(fieldErrors.unit)}
              aria-describedby={fieldErrors.unit ? "stock-material-unit-error" : undefined}
            >
              <option value="">—</option>
              {UNITS.map((value) => (
                <option key={value} value={value}>{t(`stock.unit.${value}`)}</option>
              ))}
            </select>
            <FieldError id="stock-material-unit" message={fieldErrors.unit} />
          </div>
          <div className="field">
            <label htmlFor="stock-material-supplier">{t("stock.supplierRef")}</label>
            <input
              id="stock-material-supplier"
              value={values.supplierRef}
              onChange={(event) => updateValue("supplierRef", event.target.value)}
              aria-invalid={Boolean(fieldErrors.supplierRef)}
              aria-describedby={
                fieldErrors.supplierRef ? "stock-material-supplier-error" : undefined
              }
            />
            <FieldError id="stock-material-supplier" message={fieldErrors.supplierRef} />
          </div>
          {formError ? <p className="notice notice--error" role="alert">{formError}</p> : null}
          <div className="stock-form__actions">
            <button type="submit" className="btn btn--primary" disabled={saving}>
              {saving ? t("saving") : t("stock.createMaterial")}
            </button>
            <button
              type="button"
              className="btn btn--secondary"
              onClick={() => setShowCreate(false)}
              disabled={saving}
            >
              {t("cancel")}
            </button>
          </div>
        </form>
      ) : null}

      {pendingAction ? (
        <Dialog
          title={
            pendingAction.kind === "delete"
              ? t("stock.deleteMaterialTitle")
              : t("stock.deactivateMaterialTitle")
          }
          description={
            pendingAction.kind === "delete"
              ? t("stock.deleteMaterialBody")
              : t("stock.deactivateMaterialBody")
          }
          confirmLabel={
            actionBusy
              ? pendingAction.kind === "delete" ? t("deleting") : t("stock.deactivating")
              : pendingAction.kind === "delete" ? t("delete") : t("stock.deactivateMaterial")
          }
          onCancel={() => setPendingAction(null)}
          onConfirm={() => applyMaterialAction(pendingAction)}
          destructive
          busy={actionBusy}
        />
      ) : null}
    </div>
  );
}

function readMovementFilter(): MovementFilter {
  try {
    const saved = JSON.parse(readStorage(MOVEMENT_FILTER_KEY)) as {
      materialCode?: unknown;
      cursors?: unknown;
      pageIndex?: unknown;
    };
    const cursors = Array.isArray(saved.cursors)
      ? saved.cursors.filter((cursor): cursor is string | null =>
          cursor === null || typeof cursor === "string",
        )
      : [null];
    const pageIndex =
      typeof saved.pageIndex === "number"
        ? Math.min(Math.max(saved.pageIndex, 0), Math.max(cursors.length - 1, 0))
        : 0;
    return {
      materialCode: typeof saved.materialCode === "string" ? saved.materialCode : "",
      cursors: cursors.length > 0 ? cursors : [null],
      pageIndex,
    };
  } catch {
    return { materialCode: "", cursors: [null], pageIndex: 0 };
  }
}

function newIdempotencyKey(): string {
  if (!globalThis.crypto?.randomUUID) {
    throw new Error("A secure random generator is unavailable.");
  }
  return globalThis.crypto.randomUUID();
}

function MovementsScreen({
  api,
  canManage,
}: {
  api: StockApi;
  canManage: boolean;
}) {
  const { t, locale } = useLocale();
  const [materials, setMaterials] = useState<StockMaterial[] | null>(null);
  const [materialsError, setMaterialsError] = useState("");
  const [movementFilter, setMovementFilter] = useState(readMovementFilter);
  const [page, setPage] = useState<StockMovementPage | null>(null);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState("");
  const [refresh, setRefresh] = useState(0);
  const [values, setValues] = useState<MovementValues>(EMPTY_MOVEMENT);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [formError, setFormError] = useState("");
  const [notice, setNotice] = useState("");
  const [savedMovement, setSavedMovement] = useState<StockMovement | null>(null);
  const [savedLevel, setSavedLevel] = useState<StockLevel | null>(null);
  const [submitting, setSubmitting] = useState(false);
  // Keep the key across retries until the payload changes or the write succeeds.
  const idempotencyKey = useRef<string | null>(null);
  const cursor = movementFilter.cursors[movementFilter.pageIndex] ?? undefined;
  const selectedMaterial = materials?.find(
    (material) => material.code === values.materialCode,
  );

  useEffect(() => {
    try {
      window.sessionStorage.setItem(MOVEMENT_FILTER_KEY, JSON.stringify(movementFilter));
    } catch {
      // The cursor and filter remain available for this visit when storage is disabled.
    }
  }, [movementFilter]);

  useEffect(() => {
    let cancelled = false;
    api
      .listMaterials()
      .then((result) => {
        if (!cancelled) setMaterials(result);
      })
      .catch((error: unknown) => {
        if (!cancelled) setMaterialsError(displayError(error, t("loadFailed")));
      });
    return () => {
      cancelled = true;
    };
  }, [api, t]);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    setLoadError("");
    api
      .listMovements({
        materialCode: movementFilter.materialCode || undefined,
        cursor,
        limit: PAGE_SIZE,
      })
      .then((result) => {
        if (!cancelled) setPage(result);
      })
      .catch((error: unknown) => {
        if (!cancelled) setLoadError(displayError(error, t("loadFailed")));
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [api, movementFilter.materialCode, cursor, refresh, t]);

  function updateValue(field: keyof MovementValues, value: string) {
    idempotencyKey.current = null;
    setValues((current) => ({ ...current, [field]: value }));
    setFieldErrors((current) => {
      const next = { ...current };
      delete next[field];
      if (field === "type") {
        delete next.quantity;
        delete next.reason;
      }
      return next;
    });
  }

  async function postMovement(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setFormError("");
    setFieldErrors({});
    setNotice("");
    const quantity = Number(values.quantity);
    const invalidQuantity =
      !values.quantity ||
      !Number.isFinite(quantity) ||
      (values.type === "ADJUSTMENT" ? quantity === 0 : quantity <= 0);
    if (invalidQuantity) {
      setFieldErrors({
        quantity: values.type === "ADJUSTMENT"
          ? t("stock.adjustmentQuantityNonZero")
          : t("stock.quantityPositive"),
      });
      return;
    }
    if (!values.materialCode) {
      setFieldErrors({ materialCode: t("stock.materialRequired") });
      return;
    }
    if (values.type === "ADJUSTMENT" && !values.reason.trim()) {
      setFieldErrors({ reason: t("stock.adjustmentReasonRequired") });
      return;
    }
    if (selectedMaterial?.unit === "pcs" && !Number.isInteger(quantity)) {
      setFieldErrors({ quantity: t("stock.wholeNumberRequired") });
      return;
    }

    setSubmitting(true);
    let saved: StockMovement;
    try {
      idempotencyKey.current ??= newIdempotencyKey();
      saved = await api.postMovement(
        {
          materialCode: values.materialCode,
          locationCode: values.locationCode,
          type: values.type,
          quantity,
          reason: values.type === "ADJUSTMENT" ? values.reason.trim() : null,
        },
        idempotencyKey.current,
      );
    } catch (error) {
      if (error instanceof ApiFailure) {
        setFormError(error.message);
        setFieldErrors(error.fieldErrors);
      } else {
        setFormError(t("stock.movementSaveFailed"));
      }
      setSubmitting(false);
      return;
    }

    idempotencyKey.current = null;
    setSavedMovement(saved);
    setSavedLevel(null);
    setValues((current) => ({ ...current, quantity: "", reason: "" }));
    setNotice(t("stock.movementSaved"));
    setMovementFilter((current) => ({
      ...current,
      cursors: [null],
      pageIndex: 0,
    }));
    setRefresh((current) => current + 1);
    try {
      const levels = await api.listLevels(saved.materialCode);
      setSavedLevel(
        levels.find((level) => level.locationCode === saved.locationCode) ?? null,
      );
    } catch {
      setNotice(t("stock.movementSavedRefreshFailed"));
    } finally {
      setSubmitting(false);
    }
  }

  function nextPage() {
    if (!page?.nextCursor) return;
    setMovementFilter((current) => {
      const cursors = current.cursors.slice(0, current.pageIndex + 1);
      cursors.push(page.nextCursor);
      return { ...current, cursors, pageIndex: current.pageIndex + 1 };
    });
  }

  const activeMaterials = materials?.filter((material) => material.active) ?? [];
  const hasMaterials = activeMaterials.length > 0;

  return (
    <div className="orders-page stock-page">
      <div className="orders-page__header">
        <h1>{t("stock.movementsTitle")}</h1>
      </div>

      {materialsError ? <p className="notice notice--error" role="alert">{materialsError}</p> : null}
      {materials === null && !materialsError ? <p className="loading">{t("loading")}</p> : null}

      {canManage && hasMaterials ? (
        <form className="card stock-form" onSubmit={postMovement} noValidate>
          <h2>{t("stock.postMovement")}</h2>
          <div className="field">
            <label htmlFor="stock-movement-material">{t("stock.material")}</label>
            <select
              id="stock-movement-material"
              value={values.materialCode}
              onChange={(event) => updateValue("materialCode", event.target.value)}
              required
              aria-invalid={Boolean(fieldErrors.materialCode)}
              aria-describedby={
                fieldErrors.materialCode ? "stock-movement-material-error" : undefined
              }
            >
              <option value="">—</option>
              {activeMaterials.map((material) => (
                <option key={material.id} value={material.code}>
                  {material.code} — {material.label} ({material.unit})
                </option>
              ))}
            </select>
            <FieldError id="stock-movement-material" message={fieldErrors.materialCode} />
          </div>
          <div className="field">
            <label htmlFor="stock-movement-type">{t("stock.movementType")}</label>
            <select
              id="stock-movement-type"
              value={values.type}
              onChange={(event) => updateValue("type", event.target.value as StockMovementType)}
            >
              <option value="RECEIPT">{t("stock.receipt")}</option>
              <option value="ISSUE">{t("stock.issue")}</option>
              <option value="ADJUSTMENT">{t("stock.adjustment")}</option>
            </select>
          </div>
          <div className="field">
            <label htmlFor="stock-movement-location">{t("stock.location")}</label>
            <select
              id="stock-movement-location"
              value={values.locationCode}
              onChange={(event) => updateValue("locationCode", event.target.value)}
              required
              aria-invalid={Boolean(fieldErrors.locationCode)}
              aria-describedby={
                fieldErrors.locationCode ? "stock-movement-location-error" : undefined
              }
            >
              {LOCATIONS.map((location) => <option key={location} value={location}>{location}</option>)}
            </select>
            <FieldError id="stock-movement-location" message={fieldErrors.locationCode} />
          </div>
          <div className="field">
            <label htmlFor="stock-movement-quantity">
              {t("stock.quantity")}{selectedMaterial ? ` (${selectedMaterial.unit})` : ""}
            </label>
            <input
              id="stock-movement-quantity"
              type="number"
              min={
                values.type === "ADJUSTMENT"
                  ? undefined
                  : selectedMaterial?.unit === "pcs" ? "1" : "0.001"
              }
              step={selectedMaterial?.unit === "pcs" ? "1" : "0.001"}
              value={values.quantity}
              onChange={(event) => updateValue("quantity", event.target.value)}
              required
              aria-invalid={Boolean(fieldErrors.quantity)}
              aria-describedby={
                fieldErrors.quantity ? "stock-movement-quantity-error" : undefined
              }
            />
            <FieldError id="stock-movement-quantity" message={fieldErrors.quantity} />
          </div>
          {values.type === "ADJUSTMENT" ? (
            <div className="field">
              <label htmlFor="stock-movement-reason">{t("stock.reason")}</label>
              <input
                id="stock-movement-reason"
                value={values.reason}
                onChange={(event) => updateValue("reason", event.target.value)}
                required
                aria-invalid={Boolean(fieldErrors.reason)}
                aria-describedby={
                  fieldErrors.reason ? "stock-movement-reason-error" : undefined
                }
              />
              <FieldError id="stock-movement-reason" message={fieldErrors.reason} />
            </div>
          ) : null}
          {formError ? <p className="notice notice--error" role="alert">{formError}</p> : null}
          <button type="submit" className="btn btn--primary" disabled={submitting}>
            {submitting ? t("stock.postingMovement") : t("stock.postMovement")}
          </button>
        </form>
      ) : null}

      {canManage && materials?.length === 0 ? (
        <div className="empty-state">
          <p>{t("stock.noMaterialsToMove")}</p>
          <Link className="btn btn--primary" to="/stock/materials">{t("stock.newMaterial")}</Link>
        </div>
      ) : null}
      {canManage && materials && materials.length > 0 && !hasMaterials ? (
        <div className="empty-state">{t("stock.noActiveMaterials")}</div>
      ) : null}

      {notice ? <p className="notice" role="status">{notice}</p> : null}
      {savedMovement ? (
        <section className="card card--success" aria-label={t("stock.savedMovement")}>
          <h2>{t(movementTypeKey(savedMovement.type))}: {savedMovement.materialCode}</h2>
          <p>
            {t("stock.location")}: <strong>{savedMovement.locationCode}</strong>
          </p>
          {savedLevel ? (
            <p data-testid="stock-balance-after-post">
              {t("stock.balanceAfterMove")}:{" "}
              <strong>{formatQuantity(savedLevel.quantity, locale, savedLevel.unit)}</strong>
            </p>
          ) : null}
        </section>
      ) : null}

      <section className="stock-section">
        <div className="orders-page__header">
          <h2>{t("stock.movementHistory")}</h2>
        </div>
        <div className="orders-page__filters">
          <div className="filter-group">
            <label htmlFor="stock-movement-filter">{t("stock.filterByMaterial")}</label>
            <select
              id="stock-movement-filter"
              value={movementFilter.materialCode}
              onChange={(event) =>
                setMovementFilter({
                  materialCode: event.target.value,
                  cursors: [null],
                  pageIndex: 0,
                })
              }
            >
              <option value="">{t("stock.allMaterials")}</option>
              {materials?.map((material) => (
                <option key={material.id} value={material.code}>{material.code}</option>
              ))}
            </select>
          </div>
        </div>
        {loadError ? <p className="notice notice--error" role="alert">{loadError}</p> : null}
        {loading ? <p className="loading">{t("loading")}</p> : null}
        {!loading && !loadError && page?.items.length === 0 ? (
          <p className="empty-state">{t("stock.noMovements")}</p>
        ) : null}
        {!loading && !loadError && page && page.items.length > 0 ? (
          <>
            <MovementTable movements={page.items} materials={materials ?? []} locale={locale} />
            <div className="stock-pagination" aria-label={t("stock.pagination")}>
              <button
                type="button"
                className="btn btn--secondary"
                onClick={() =>
                  setMovementFilter((current) => ({
                    ...current,
                    pageIndex: Math.max(0, current.pageIndex - 1),
                  }))
                }
                disabled={movementFilter.pageIndex === 0 || loading}
              >
                {t("stock.previousPage")}
              </button>
              <span>{t("stock.page")} {movementFilter.pageIndex + 1}</span>
              <button
                type="button"
                className="btn btn--secondary"
                onClick={nextPage}
                disabled={!page.nextCursor || loading}
              >
                {t("stock.nextPage")}
              </button>
            </div>
          </>
        ) : null}
      </section>
    </div>
  );
}

function LevelsScreen({ api }: { api: StockApi }) {
  const { t, locale } = useLocale();
  const [filter, setFilter] = useState(() => readStorage(LEVEL_FILTER_KEY));
  const [materials, setMaterials] = useState<StockMaterial[]>([]);
  const [levels, setLevels] = useState<StockLevel[] | null>(null);
  const [movements, setMovements] = useState<StockMovementPage | null>(null);
  const [loading, setLoading] = useState(true);
  const [materialsError, setMaterialsError] = useState("");
  const [levelsError, setLevelsError] = useState("");
  const [movementsError, setMovementsError] = useState("");

  useEffect(() => {
    try {
      window.sessionStorage.setItem(LEVEL_FILTER_KEY, filter);
    } catch {
      // The filter remains available for this visit when storage is disabled.
    }
  }, [filter]);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    setLevels(null);
    setMovements(null);
    setMaterialsError("");
    setLevelsError("");
    setMovementsError("");
    Promise.allSettled([
      api.listMaterials(),
      api.listLevels(filter || undefined),
      api.listMovements({ materialCode: filter || undefined, limit: 10 }),
    ])
      .then(([materialsResult, levelsResult, movementsResult]) => {
        if (cancelled) return;
        if (materialsResult.status === "fulfilled") {
          setMaterials(materialsResult.value);
        } else {
          setMaterialsError(displayError(materialsResult.reason, t("loadFailed")));
        }
        if (levelsResult.status === "fulfilled") {
          setLevels(levelsResult.value);
        } else {
          setLevelsError(displayError(levelsResult.reason, t("loadFailed")));
        }
        if (movementsResult.status === "fulfilled") {
          setMovements(movementsResult.value);
        } else {
          setMovementsError(displayError(movementsResult.reason, t("loadFailed")));
        }
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [api, filter, t]);

  return (
    <div className="orders-page stock-page">
      <div className="orders-page__header">
        <h1>{t("stock.levelsTitle")}</h1>
      </div>
      <div className="orders-page__filters">
        <div className="filter-group">
          <label htmlFor="stock-level-filter">{t("stock.filterByMaterial")}</label>
          <select
            id="stock-level-filter"
            value={filter}
            onChange={(event) => setFilter(event.target.value)}
          >
            <option value="">{t("stock.allMaterials")}</option>
            {materials.map((material) => (
              <option key={material.id} value={material.code}>{material.code}</option>
            ))}
          </select>
        </div>
      </div>
      {materialsError ? <p className="notice notice--error" role="alert">{materialsError}</p> : null}
      {levelsError ? <p className="notice notice--error" role="alert">{levelsError}</p> : null}
      {loading ? <p className="loading">{t("loading")}</p> : null}
      {!loading && !levelsError && levels?.length === 0 ? (
        <div className="empty-state">
          <p>{t("stock.noLevels")}</p>
          <Link to="/stock/materials">{t("stock.materialsTitle")}</Link>
        </div>
      ) : null}
      {!loading && !levelsError && levels && levels.length > 0 ? (
        <div className="stock-table-wrap">
          <table className="orders-table">
            <caption className="visually-hidden">{t("stock.levelsTitle")}</caption>
            <thead>
              <tr>
                <th>{t("stock.material")}</th>
                <th>{t("stock.location")}</th>
                <th>{t("stock.balance")}</th>
              </tr>
            </thead>
            <tbody>
              {levels.map((level) => (
                <tr key={`${level.materialId}-${level.locationCode}`}>
                  <td>
                    <span className="font-mono font-bold">{level.materialCode}</span>
                    <span className="stock-secondary-text"> — {level.materialLabel}</span>
                  </td>
                  <td>{level.locationCode}</td>
                  <td>{formatQuantity(level.quantity, locale, level.unit)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ) : null}

      <section className="stock-section">
        <div className="orders-page__header">
          <h2>{t("stock.recentMovements")}</h2>
          <Link to="/stock/movements">{t("stock.viewMovementHistory")}</Link>
        </div>
        {movementsError ? <p className="notice notice--error" role="alert">{movementsError}</p> : null}
        {!loading && !movementsError && movements?.items.length === 0 ? (
          <p className="empty-state">{t("stock.noMovements")}</p>
        ) : null}
        {!loading && !movementsError && movements && movements.items.length > 0 ? (
          <MovementTable movements={movements.items} materials={materials} locale={locale} />
        ) : null}
      </section>
    </div>
  );
}

export function StockPage({
  screen,
  api = httpStockApi,
  canManage = false,
}: Props) {
  if (screen === "materials") return <MaterialsScreen api={api} canManage={canManage} />;
  if (screen === "movements") return <MovementsScreen api={api} canManage={canManage} />;
  return <LevelsScreen api={api} />;
}
