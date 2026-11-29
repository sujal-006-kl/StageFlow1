import React, { useEffect, useMemo, useState } from "react";
import { getAdminAllUsers, updateUser, deleteUser } from "../services/userService";
import { useAuth } from "../context/AuthContext";
import { getErrorMessage } from "../services/api";
import ErrorMessage from "../components/ErrorMessage";
import { PageHeader, EmptyState } from "../components/ui";
import { Search, Trash2, Users as UsersIcon, CheckCircle2 } from "lucide-react";

const Users = () => {
  const { user: me } = useAuth();
  const [users, setUsers] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [query, setQuery] = useState("");
  const [role, setRole] = useState("ALL");
  const [busyId, setBusyId] = useState(null);
  const [notice, setNotice] = useState("");

  const load = async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await getAdminAllUsers();
      setUsers(Array.isArray(data) ? data : []);
    } catch (err) {
      setError(getErrorMessage(err, "We couldn't load the member list."));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const isMe = (u) => u.email?.toLowerCase() === me?.email?.toLowerCase();

  const changeRole = async (u, newRole) => {
    if (!window.confirm(`Make ${u.name} ${newRole === "ADMIN" ? "an admin" : "a regular member"}?`)) return;
    setBusyId(u.id);
    try {
      const updated = await updateUser(u.id, { role: newRole });
      setUsers((list) => list.map((x) => (x.id === u.id ? updated : x)));
      setNotice(`${u.name} is now ${newRole === "ADMIN" ? "an admin" : "a member"}.`);
    } catch (err) {
      alert(getErrorMessage(err, "Couldn't change the role."));
    } finally {
      setBusyId(null);
    }
  };

  const remove = async (u) => {
    if (!window.confirm(`Delete ${u.name}'s account? This can't be undone.`)) return;
    setBusyId(u.id);
    try {
      await deleteUser(u.id);
      setUsers((list) => list.filter((x) => x.id !== u.id));
      setNotice(`${u.name}'s account was deleted.`);
    } catch (err) {
      alert(getErrorMessage(err, "Couldn't delete the account."));
    } finally {
      setBusyId(null);
    }
  };

  const visible = useMemo(() => {
    const q = query.trim().toLowerCase();
    return users
      .filter((u) => (role === "ALL" || u.role === role) && (!q || [u.name, u.email].some((f) => f?.toLowerCase().includes(q))))
      .sort((a, b) => a.id - b.id);
  }, [users, query, role]);

  const joined = (d) => (d ? new Date(d).toLocaleDateString(undefined, { day: "numeric", month: "short", year: "numeric" }) : "—");

  return (
    <div className="page">
      <PageHeader eyebrow="Admin" title="Members" description="Everyone with an account. Promote trusted people to admin, or remove accounts." />

      {notice && <div className="alert alert-success mb-5" role="status"><CheckCircle2 className="w-4 h-4 shrink-0 mt-0.5" /> {notice}</div>}

      <div className="flex flex-col sm:flex-row gap-3 mb-5">
        <div className="relative flex-1 max-w-md">
          <Search className="w-4 h-4 text-faint absolute left-3.5 top-1/2 -translate-y-1/2" aria-hidden="true" />
          <label htmlFor="user-search" className="sr-only">Search members</label>
          <input id="user-search" type="search" className="input pl-10" value={query} onChange={(e) => setQuery(e.target.value)} placeholder="Search by name or email" />
        </div>
        <label htmlFor="user-role" className="sr-only">Role</label>
        <select id="user-role" className="input sm:w-44" value={role} onChange={(e) => setRole(e.target.value)}>
          <option value="ALL">All roles</option>
          <option value="USER">Members</option>
          <option value="ADMIN">Admins</option>
        </select>
      </div>

      {loading ? (
        <div className="card h-72 animate-pulse" aria-hidden="true" />
      ) : error ? (
        <ErrorMessage message={error} onRetry={load} />
      ) : visible.length === 0 ? (
        <EmptyState icon={UsersIcon} title="No members match" body="Try a different name, email or role." />
      ) : (
        <div className="card overflow-x-auto">
          <table className="table min-w-[40rem]">
            <thead>
              <tr><th>Member</th><th>Joined</th><th>Role</th><th className="text-right"><span className="sr-only">Actions</span></th></tr>
            </thead>
            <tbody>
              {visible.map((u) => (
                <tr key={u.id}>
                  <td>
                    <div className="flex items-center gap-3">
                      <span className="w-9 h-9 rounded-full bg-surface-2 flex items-center justify-center font-bold text-sm shrink-0" aria-hidden="true">
                        {u.name?.charAt(0).toUpperCase()}
                      </span>
                      <div className="min-w-0">
                        <div className="font-semibold truncate">
                          {u.name} {isMe(u) && <span className="badge badge-highlight ml-1">You</span>}
                        </div>
                        <div className="text-xs text-muted truncate">{u.email}</div>
                      </div>
                    </div>
                  </td>
                  <td className="whitespace-nowrap text-muted">{joined(u.createdAt)}</td>
                  <td>
                    <label htmlFor={`role-${u.id}`} className="sr-only">Role for {u.name}</label>
                    <select
                      id={`role-${u.id}`}
                      className="input !min-h-0 !py-1.5 w-32 text-sm"
                      value={u.role}
                      disabled={isMe(u) || busyId === u.id}
                      onChange={(e) => changeRole(u, e.target.value)}
                      title={isMe(u) ? "You can't change your own role" : undefined}
                    >
                      <option value="USER">Member</option>
                      <option value="ADMIN">Admin</option>
                    </select>
                  </td>
                  <td className="text-right">
                    {!isMe(u) && (
                      <button onClick={() => remove(u)} disabled={busyId === u.id} className="icon-btn hover:!text-danger" aria-label={`Delete ${u.name}`} title="Delete account">
                        <Trash2 className="w-4 h-4" />
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
};

export default Users;
