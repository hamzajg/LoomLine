import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import type { SectionGrant } from "./access";
import { App } from "./App";

/** A minimal fetch Response stand-in (jsdom keeps `Response` optional). */
function jsonResponse(body: unknown, status = 200) {
  return {
    status,
    ok: status >= 200 && status < 300,
    json: async () => body,
  } as unknown as Response;
}

const planner = {
  username: "planner",
  displayName: "Nadia Planner",
  roles: ["production-planner"],
};

/** The planner's projection of the taxonomy, as /api/navigation serves it. */
const plannerGrants: SectionGrant[] = [
  { id: "production", view: true, manage: true },
  { id: "stock", view: true, manage: false },
  { id: "commercial", view: true, manage: false },
  { id: "quality", view: false, manage: false },
  { id: "equipment", view: false, manage: false },
  { id: "hr", view: false, manage: false },
  { id: "access", view: false, manage: false },
];

let fetchMock: ReturnType<typeof vi.fn>;

function mockApi(session: unknown, grants: SectionGrant[] = plannerGrants) {
  fetchMock.mockImplementation((input: RequestInfo | URL) => {
    const url = String(input);
    if (url === "/api/auth/session") return Promise.resolve(jsonResponse(session));
    if (url === "/api/navigation") return Promise.resolve(jsonResponse({ sections: grants }));
    return Promise.resolve(jsonResponse({}, 404));
  });
}

const inventoryManagerGrants = plannerGrants.map((grant) =>
  grant.id === "stock" ? { ...grant, manage: true } : grant,
);

type TestStockMaterial = {
  id: string;
  code: string;
  label: string;
  kind: string;
  unit: string;
  supplierRef: string | null;
  active: boolean;
  hasMovements: boolean;
};

type TestStockLevel = {
  materialId: string;
  materialCode: string;
  materialLabel: string;
  locationCode: string;
  unit: string;
  quantity: number;
};

type TestStockMovement = {
  id: string;
  materialId: string;
  materialCode: string;
  locationCode: string;
  type: string;
  quantity: number;
  reason: string | null;
  actorId: string;
  createdAt: string;
};

const stockMaterial: TestStockMaterial = {
  id: "material-1",
  code: "MAT-THREAD-COTTON-20",
  label: "Cotton thread 20",
  kind: "THREAD",
  unit: "kg",
  supplierRef: "SUP-1",
  active: true,
  hasMovements: true,
};

const stockLevels: TestStockLevel[] = [
  {
    materialId: stockMaterial.id,
    materialCode: stockMaterial.code,
    materialLabel: stockMaterial.label,
    locationCode: "MAIN",
    unit: "kg",
    quantity: 70,
  },
  {
    materialId: stockMaterial.id,
    materialCode: stockMaterial.code,
    materialLabel: stockMaterial.label,
    locationCode: "SECONDARY",
    unit: "kg",
    quantity: 0,
  },
];

const stockMovement: TestStockMovement = {
  id: "movement-1",
  materialId: stockMaterial.id,
  materialCode: stockMaterial.code,
  locationCode: "MAIN",
  type: "RECEIPT",
  quantity: 70,
  reason: "opening stock",
  actorId: "inventory",
  createdAt: "2026-12-02T09:00:00Z",
};

function mockStockApi(
  session: unknown,
  grants: SectionGrant[],
  initial: {
    materials?: TestStockMaterial[];
    levels?: TestStockLevel[];
    movements?: TestStockMovement[];
    nextCursor?: string | null;
    movementFailure?: { message: string; fieldErrors: Record<string, string> };
  } = {},
) {
  let materials = initial.materials ?? [stockMaterial];
  let levels = initial.levels ?? stockLevels;
  const movements = initial.movements ?? [stockMovement];
  let postedMovement: TestStockMovement | null = null;

  fetchMock.mockImplementation((input: RequestInfo | URL, init?: RequestInit) => {
    const url = String(input);
    if (url === "/api/auth/session") return Promise.resolve(jsonResponse(session));
    if (url === "/api/navigation") return Promise.resolve(jsonResponse({ sections: grants }));
    if (url === "/api/stock/materials" && init?.method === "POST") {
      const body = JSON.parse(String(init.body)) as Partial<typeof stockMaterial>;
      const created = { ...stockMaterial, ...body, id: "material-new", hasMovements: false };
      materials = [...materials, created];
      return Promise.resolve(jsonResponse(created, 201));
    }
    if (url.endsWith("/deactivate") && init?.method === "POST") {
      const id = url.split("/").at(-2);
      const updated = materials.find((material) => material.id === id);
      if (!updated) return Promise.resolve(jsonResponse({}, 404));
      const deactivated = { ...updated, active: false };
      materials = materials.map((material) => material.id === id ? deactivated : material);
      return Promise.resolve(jsonResponse(deactivated));
    }
    if (url.startsWith("/api/stock/materials/") && init?.method === "DELETE") {
      const id = url.split("/").at(-1);
      materials = materials.filter((material) => material.id !== id);
      return Promise.resolve(jsonResponse(null, 204));
    }
    if (url.startsWith("/api/stock/materials")) {
      return Promise.resolve(jsonResponse(materials));
    }
    if (url.startsWith("/api/stock/movements") && init?.method === "POST") {
      if (initial.movementFailure) {
        return Promise.resolve(
          jsonResponse(
            {
              code: "VALIDATION_FAILED",
              ...initial.movementFailure,
            },
            400,
          ),
        );
      }
      const body = JSON.parse(String(init.body)) as {
        materialCode: string;
        locationCode: string;
        type: string;
        quantity: number;
        reason: string | null;
      };
      postedMovement = {
        ...stockMovement,
        id: "movement-new",
        materialCode: body.materialCode,
        locationCode: body.locationCode,
        type: body.type,
        quantity: body.quantity,
        reason: body.reason,
        createdAt: "2026-12-02T09:30:00Z",
      };
      levels = levels.map((level) =>
        level.locationCode === body.locationCode
          ? {
              ...level,
              quantity:
                body.type === "ISSUE"
                  ? level.quantity - body.quantity
                  : level.quantity + body.quantity,
            }
          : level,
      );
      return Promise.resolve(jsonResponse(postedMovement, 201));
    }
    if (url.startsWith("/api/stock/movements")) {
      const requestUrl = new URL(url, "http://localhost");
      const cursor = requestUrl.searchParams.get("cursor");
      return Promise.resolve(
        jsonResponse({
          items: postedMovement ? [postedMovement, ...movements] : movements,
          nextCursor: cursor ? null : initial.nextCursor ?? null,
        }),
      );
    }
    if (url.startsWith("/api/stock/levels")) {
      return Promise.resolve(jsonResponse(levels));
    }
    return Promise.resolve(jsonResponse({}, 404));
  });
}

beforeEach(() => {
  fetchMock = vi.fn();
  vi.stubGlobal("fetch", fetchMock);
  window.history.replaceState(null, "", "/quality/controls");
});

afterEach(() => {
  vi.unstubAllGlobals();
});

describe("auth-and-app-shell — Wave 2", () => {
  it("Unauthenticated visitor is redirected to sign-in", async () => {
    window.history.replaceState(null, "", "/production/orders");
    fetchMock.mockResolvedValue(jsonResponse(null, 401));

    render(<App />);

    await waitFor(() => expect(screen.getByTestId("sign-in")).toBeInTheDocument());
    expect(fetchMock).toHaveBeenCalledWith("/api/auth/session", expect.anything());
    // The originally requested route is not shown.
    expect(
      screen.queryByRole("navigation", { name: /sections/i }),
    ).not.toBeInTheDocument();
    expect(screen.queryByTestId("app-shell")).not.toBeInTheDocument();
  });

  it("Valid credentials sign a user in", async () => {
    window.history.replaceState(null, "", "/production/orders");
    mockApi(planner);

    render(<App />);

    await waitFor(() => expect(screen.getByTestId("app-shell")).toBeInTheDocument());
    expect(screen.getByText("Nadia Planner")).toBeInTheDocument();
    expect(
      screen.getByRole("navigation", { name: /sections/i }),
    ).toBeInTheDocument();
    expect(screen.queryByTestId("sign-in")).not.toBeInTheDocument();
  });

  it("Signing out ends the session", async () => {
    window.history.replaceState(null, "", "/production/orders");
    mockApi(planner);

    render(<App />);
    await waitFor(() => expect(screen.getByTestId("app-shell")).toBeInTheDocument());

    // Sign-out leaves through the API so the server clears the session cookie.
    expect(screen.getByRole("link", { name: /sign out/i })).toHaveAttribute(
      "href",
      "/api/auth/logout",
    );
  });
});

describe("order intake — routed surfaces", () => {
  it("serves the new-order form as an addressable page", async () => {
    window.history.replaceState(null, "", "/production/orders/new");
    mockApi(planner);

    render(<App />);

    await waitFor(() =>
      expect(screen.getByText("New production order")).toBeInTheDocument(),
    );
    expect(window.location.pathname).toBe("/production/orders/new");
    // The route is reachable but not advertised as a sidebar link.
    expect(
      screen.queryByRole("link", { name: /^new order$/i }),
    ).not.toBeInTheDocument();
  });

  it("refuses the new-order page without manage rights", async () => {
    const viewerGrants = plannerGrants.map((grant) =>
      grant.id === "production" ? { ...grant, manage: false } : grant,
    );
    window.history.replaceState(null, "", "/production/orders/new");
    mockApi(planner, viewerGrants);

    render(<App />);

    await waitFor(() =>
      expect(screen.getByTestId("access-denied")).toBeInTheDocument(),
    );
    expect(screen.queryByText("New production order")).not.toBeInTheDocument();
  });
});

describe("stock-and-materials — Wave 2", () => {
  it("Post a movement from the stock screen", async () => {
    const user = userEvent.setup();
    window.history.replaceState(null, "", "/stock/movements");
    mockStockApi(planner, inventoryManagerGrants);

    render(<App />);

    await screen.findByRole("heading", { name: "Stock movements" });
    await user.selectOptions(
      await screen.findByLabelText("Material"),
      stockMaterial.code,
    );
    await user.selectOptions(screen.getByLabelText("Movement type"), "ISSUE");
    await user.selectOptions(screen.getByLabelText("Location"), "MAIN");
    await user.type(screen.getByLabelText(/Quantity/), "10");
    await user.click(screen.getByRole("button", { name: "Post movement" }));

    expect(await screen.findByText("60 kg")).toBeInTheDocument();
    expect(
      screen.getByRole("heading", { name: `Issue: ${stockMaterial.code}` }),
    ).toBeInTheDocument();

    const post = fetchMock.mock.calls.find(
      ([input, init]) =>
        String(input).startsWith("/api/stock/movements") &&
        (init as RequestInit | undefined)?.method === "POST",
    );
    expect(post).toBeDefined();
    expect(
      ((post?.[1] as RequestInit).headers as Record<string, string>)["Idempotency-Key"],
    ).toBeTruthy();
  });

  it("Adjust stock with a required reason", async () => {
    const user = userEvent.setup();
    window.history.replaceState(null, "", "/stock/movements");
    mockStockApi(planner, inventoryManagerGrants);

    render(<App />);

    await user.selectOptions(
      await screen.findByLabelText("Material"),
      stockMaterial.code,
    );
    await user.selectOptions(screen.getByLabelText("Movement type"), "ADJUSTMENT");
    await user.type(screen.getByLabelText(/Quantity/), "-5");
    await user.click(screen.getByRole("button", { name: "Post movement" }));

    expect(await screen.findByText("Give a reason for this adjustment.")).toBeInTheDocument();
    expect(
      fetchMock.mock.calls.some(
        ([input, init]) =>
          String(input) === "/api/stock/movements" &&
          (init as RequestInit | undefined)?.method === "POST",
      ),
    ).toBe(false);

    await user.type(screen.getByLabelText("Reason"), "Cycle count");
    await user.click(screen.getByRole("button", { name: "Post movement" }));

    expect(await screen.findByText("65 kg")).toBeInTheDocument();
    const post = fetchMock.mock.calls.find(
      ([input, init]) =>
        String(input) === "/api/stock/movements" &&
        (init as RequestInit | undefined)?.method === "POST",
    );
    expect(JSON.parse(String((post?.[1] as RequestInit).body))).toMatchObject({
      type: "ADJUSTMENT",
      quantity: -5,
      reason: "Cycle count",
    });
  });

  it("Prevent deleting a material that has movements", async () => {
    const user = userEvent.setup();
    const unusedMaterial = {
      ...stockMaterial,
      id: "material-unused",
      code: "MAT-UNUSED",
      hasMovements: false,
    };
    window.history.replaceState(null, "", "/stock/materials");
    mockStockApi(planner, inventoryManagerGrants, {
      materials: [stockMaterial, unusedMaterial],
    });

    render(<App />);

    const historicRow = await screen.findByRole("row", {
      name: new RegExp(stockMaterial.code),
    });
    const unusedRow = screen.getByRole("row", { name: /MAT-UNUSED/ });
    expect(within(historicRow).getByRole("button", { name: "Deactivate" })).toBeInTheDocument();
    expect(within(historicRow).queryByRole("button", { name: "Delete" })).not.toBeInTheDocument();
    expect(within(unusedRow).getByRole("button", { name: "Delete" })).toBeInTheDocument();

    await user.click(within(historicRow).getByRole("button", { name: "Deactivate" }));
    const deactivateDialog = screen.getByRole("dialog");
    await user.click(within(deactivateDialog).getByRole("button", { name: "Deactivate" }));
    expect(await screen.findByText("Inactive")).toBeInTheDocument();

    await user.click(within(unusedRow).getByRole("button", { name: "Delete" }));
    const deleteDialog = screen.getByRole("dialog");
    await user.click(within(deleteDialog).getByRole("button", { name: "Delete" }));
    await waitFor(() => expect(screen.queryByText("MAT-UNUSED")).not.toBeInTheDocument());
  });

  it("View stock levels read-only as supervisor", async () => {
    window.history.replaceState(null, "", "/stock/levels");
    mockStockApi(planner, plannerGrants, {
      levels: stockLevels.map((level, index) =>
        index === 0 ? { ...level, quantity: 60 } : level,
      ),
      movements: [{ ...stockMovement, type: "ISSUE", quantity: 10 }],
    });

    render(<App />);

    expect(await screen.findByRole("heading", { name: "Stock levels" })).toBeInTheDocument();
    expect(await screen.findByText("60 kg")).toBeInTheDocument();
    expect(screen.getByTestId("stock-movement-movement-1")).toHaveTextContent("Issue");
    expect(screen.queryByRole("button", { name: "Post movement" })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "New material" })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /edit|delete/i })).not.toBeInTheDocument();
  });

  it("uses the movement cursor and keeps the material filter on the next page", async () => {
    const user = userEvent.setup();
    window.history.replaceState(null, "", "/stock/movements");
    mockStockApi(planner, plannerGrants, { nextCursor: "next-page-token" });

    render(<App />);

    await screen.findByTestId("stock-movement-movement-1");
    await user.selectOptions(
      screen.getByLabelText("Filter by material"),
      stockMaterial.code,
    );
    await waitFor(() =>
      expect(
        fetchMock.mock.calls.some(
          ([input]) =>
            new URL(String(input), "http://localhost").searchParams.get("materialCode") ===
            stockMaterial.code,
        ),
      ).toBe(true),
    );
    await user.click(await screen.findByRole("button", { name: "Next page" }));

    expect(await screen.findByText("Page 2")).toBeInTheDocument();
    const movementRequest = fetchMock.mock.calls
      .map(([input]) => new URL(String(input), "http://localhost"))
      .filter((url) => url.pathname === "/api/stock/movements")
      .at(-1);
    expect(movementRequest?.searchParams.get("materialCode")).toBe(stockMaterial.code);
    expect(movementRequest?.searchParams.get("cursor")).toBe("next-page-token");
  });

  it("keeps the movement form values and shows field-level API errors", async () => {
    const user = userEvent.setup();
    window.history.replaceState(null, "", "/stock/movements");
    mockStockApi(planner, inventoryManagerGrants, {
      movementFailure: {
        message: "The movement could not be posted.",
        fieldErrors: { quantity: "Use no more than three decimal places." },
      },
    });

    render(<App />);

    await user.selectOptions(
      await screen.findByLabelText("Material"),
      stockMaterial.code,
    );
    await user.type(screen.getByLabelText(/Quantity/), "1.2345");
    await user.click(screen.getByRole("button", { name: "Post movement" }));

    const quantity = screen.getByLabelText(/Quantity/);
    expect(quantity).toHaveValue(1.2345);
    expect(quantity).toHaveAttribute("aria-invalid", "true");
    expect(screen.getByText("Use no more than three decimal places.")).toBeInTheDocument();
  });

  it("Show an empty stock workspace with a create path", async () => {
    const user = userEvent.setup();
    window.history.replaceState(null, "", "/stock/materials");
    mockStockApi(planner, inventoryManagerGrants, { materials: [] });

    render(<App />);

    expect(await screen.findByTestId("stock-materials-empty")).toHaveTextContent(
      "No materials yet.",
    );
    await user.click(screen.getByRole("button", { name: "New material" }));
    await user.type(screen.getByLabelText("Code"), "MAT-NEW");
    await user.type(screen.getByLabelText("Label"), "New material");
    await user.selectOptions(screen.getByLabelText("Kind"), "THREAD");
    await user.selectOptions(screen.getByLabelText("Unit"), "kg");
    await user.click(screen.getByRole("button", { name: "Create material" }));

    expect(await screen.findByText("MAT-NEW")).toBeInTheDocument();
    expect(screen.getByRole("status")).toHaveTextContent("Material saved.");
  });

  it("shows the same empty materials state without a create action for a supervisor", async () => {
    window.history.replaceState(null, "", "/stock/materials");
    mockStockApi(planner, plannerGrants, { materials: [] });

    render(<App />);

    expect(await screen.findByTestId("stock-materials-empty")).toHaveTextContent(
      "No materials yet.",
    );
    expect(screen.queryByRole("button", { name: "New material" })).not.toBeInTheDocument();
  });
});

describe("auth-and-app-shell — Wave 3", () => {
  it("Navigation is limited to the role's sections", async () => {
    window.history.replaceState(null, "", "/production/orders");
    mockApi(planner);

    render(<App />);
    await waitFor(() => expect(screen.getByTestId("app-shell")).toBeInTheDocument());

    const nav = screen.getByRole("navigation", { name: /sections/i });
    // Granted: production (view+manage), stock, commercial (view).
    expect(nav).toHaveTextContent(/production/i);
    expect(nav).toHaveTextContent(/stock/i);
    expect(nav).toHaveTextContent(/commercial/i);
    // Not granted: quality, equipment, hr, access.
    expect(nav).not.toHaveTextContent(/quality/i);
    expect(nav).not.toHaveTextContent(/equipment/i);
    expect(nav).not.toHaveTextContent(/workforce/i);
    expect(nav).not.toHaveTextContent(/access/i);
  });

  it("Access-denied state for an ungranted route", async () => {
    window.history.replaceState(null, "", "/quality/controls");
    mockApi(planner);

    render(<App />);
    await waitFor(() => expect(screen.getByTestId("access-denied")).toBeInTheDocument());
    // F6 fix: breadcrumb now shows the denied section (Quality / Controls) instead of Home
    expect(screen.getByText(/controls/i)).toBeInTheDocument();
    expect(screen.getByText(/quality/i)).toBeInTheDocument();
  });
});
