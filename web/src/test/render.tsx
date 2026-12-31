import type { ReactElement } from "react";
import { render } from "@testing-library/react";
import { RouterProvider, createMemoryRouter } from "react-router-dom";
import { AppProvider } from "../app/AppStore";
import { routes } from "../App";

export function renderApp(initialEntries: string[] = ["/"]) {
  const router = createMemoryRouter(routes, { initialEntries });
  const result = render(
    <AppProvider>
      <RouterProvider router={router} />
    </AppProvider>,
  );
  return { ...result, router };
}

export function renderElement(element: ReactElement): ReturnType<typeof render> {
  return render(element);
}
