import { createRoot } from "react-dom/client";
import "./styles.css";
import App from "./App";
import { AppProvider } from "./app/AppStore";

const root = document.getElementById("root");
if (root) {
  createRoot(root).render(
    <AppProvider>
      <App />
    </AppProvider>,
  );
}
