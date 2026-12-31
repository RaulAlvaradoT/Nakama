import { RouterProvider, createHashRouter, type RouteObject } from "react-router-dom";
import AppShell from "./components/AppShell";
import ArcScreen from "./screens/ArcScreen";
import HomeScreen from "./screens/HomeScreen";
import NotFoundScreen from "./screens/NotFoundScreen";
import ProfilesScreen from "./screens/ProfilesScreen";
import PlayerScreen from "./screens/PlayerScreen";
import SagaScreen from "./screens/SagaScreen";
import SearchScreen from "./screens/SearchScreen";
import SettingsScreen from "./screens/SettingsScreen";

export const routes: RouteObject[] = [
  { path: "/perfiles", element: <ProfilesScreen /> },
  {
    path: "/",
    element: <AppShell />,
    children: [
      { index: true, element: <HomeScreen /> },
      { path: "saga/:slug", element: <SagaScreen /> },
      { path: "arco/:slug", element: <ArcScreen /> },
      { path: "buscar", element: <SearchScreen /> },
      { path: "ver/:episodeKey", element: <PlayerScreen /> },
      { path: "ajustes", element: <SettingsScreen /> },
      { path: "*", element: <NotFoundScreen /> },
    ],
  },
];

const hashRouter = createHashRouter(routes);

export default function App() {
  return <RouterProvider router={hashRouter} />;
}
