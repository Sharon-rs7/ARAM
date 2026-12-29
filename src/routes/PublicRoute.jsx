import { Navigate, Outlet } from "react-router-dom";
import { useAuth } from "@/context/AuthContext";
import { normalizeRole } from "@/utils/roleLabels";

const PublicRoute = ({ children }) => {
  const { isAuthenticated, role } = useAuth();

  if (isAuthenticated) {
    const userRole = normalizeRole(role);
    if (userRole === "SUPER_ADMIN") {
      return <Navigate to="/superadmin/dashboard" replace />;
    } else if (userRole === "ADMIN") {
      return <Navigate to="/admin/dashboard" replace />;
    } else if (userRole === "GUIDE") {
      return <Navigate to="/guide/dashboard" replace />;
    } else {
      return <Navigate to="/citizen/dashboard" replace />;
    }
  }

  return children ? children : <Outlet />;
};

export default PublicRoute;
