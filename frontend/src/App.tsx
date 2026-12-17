import { useCallback, useState } from "react";
import { BrowserRouter, Navigate, NavLink, Route, Routes } from "react-router-dom";
import { tokenStore } from "./api";
import ForgotPasswordPage from "./pages/ForgotPasswordPage";
import LoginPage from "./pages/LoginPage";
import PortfolioPage from "./pages/PortfolioPage";
import ResetPasswordPage from "./pages/ResetPasswordPage";
import StocksPage from "./pages/StocksPage";

export default function App() {
  const [loggedIn, setLoggedIn] = useState(() => tokenStore.get() !== null);

  // Used on logout and when the backend rejects the token (401).
  const logout = useCallback(() => {
    tokenStore.clear();
    setLoggedIn(false);
  }, []);

  return (
    <BrowserRouter>
      {loggedIn && (
        <header className="topbar">
          <span className="brand">Stock Trading</span>
          <NavLink to="/stocks">Stocks</NavLink>
          <NavLink to="/portfolio">Portfolio</NavLink>
          <button type="button" className="link right" onClick={logout}>
            Log out
          </button>
        </header>
      )}

      <Routes>
        <Route
          path="/login"
          element={loggedIn ? <Navigate to="/stocks" /> : <LoginPage onLogin={() => setLoggedIn(true)} />}
        />
        <Route path="/forgot-password" element={<ForgotPasswordPage />} />
        <Route path="/reset-password" element={<ResetPasswordPage />} />
        <Route
          path="/stocks"
          element={loggedIn ? <StocksPage onUnauthorized={logout} /> : <Navigate to="/login" />}
        />
        <Route
          path="/portfolio"
          element={loggedIn ? <PortfolioPage onUnauthorized={logout} /> : <Navigate to="/login" />}
        />
        <Route path="*" element={<Navigate to={loggedIn ? "/stocks" : "/login"} />} />
      </Routes>
    </BrowserRouter>
  );
}
