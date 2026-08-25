import { Link, Outlet, useNavigate } from "react-router-dom";
import { useAuth } from "../context/AuthContext";

export default function Layout() {
  const { isAuthenticated, logout } = useAuth();
  const navigate = useNavigate();

  const handleLogout = async () => {
    await logout();
    navigate("/login");
  };

  return (
    <div className="min-h-screen bg-black">
      <nav className="bg-neutral-900 text-white px-6 py-4 flex gap-6 items-center border-b border-neutral-800">
        <Link to="/" className="font-bold text-violet-400">
          Home
        </Link>

        {isAuthenticated ? (
          <>
            <Link to="/dashboard">Dashboard</Link>
            <Link to="/workspaces">Workspaces</Link>
            <button onClick={handleLogout} className="ml-auto text-neutral-300 hover:text-white">
              Logout
            </button>
          </>
        ) : (
          <>
            <Link to="/login">Login</Link>
            <Link to="/register" className="ml-auto">
              Register
            </Link>
          </>
        )}
      </nav>
      <main className="p-6 text-white">
        <Outlet />
      </main>
    </div>
  );
}