import { RouterProvider, createHashRouter, type RouteObject } from "react-router-dom";
import AppShell from "./components/AppShell";
import HomeScreen from "./screens/HomeScreen";
import NotFoundScreen from "./screens/NotFoundScreen";
import ProfilesScreen from "./screens/ProfilesScreen";
import SettingsScreen from "./screens/SettingsScreen";

export const routes: RouteObject[] = [
  { path: "/perfiles", element: <ProfilesScreen /> },
  {
    path: "/",
    element: <AppShell />,
    children: [
      { index: true, element: <HomeScreen /> },
      { path: "ajustes", element: <SettingsScreen /> },
      { path: "*", element: <NotFoundScreen /> },
    ],
  },
];

const hashRouter = createHashRouter(routes);

export default function App() {
  return <RouterProvider router={hashRouter} />;
}
