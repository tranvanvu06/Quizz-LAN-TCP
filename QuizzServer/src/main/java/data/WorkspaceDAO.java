package data;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;

import model.Workspace;
import utils.SQLUtils;

public class WorkspaceDAO implements interfaceDAO<Workspace> {
    private Workspace workspace;
    Connection con;

    @Override
    public ArrayList<Workspace> getAll() {
        ArrayList<Workspace> result = new ArrayList<>();
        String query = "SELECT WorkspaceID, Name, Pin, Archived FROM Workspaces WHERE Archived = 0 ORDER BY WorkspaceID";
        // A failed connection must not look like an empty database to the workspace picker.
        try (Connection connection = SQLUtils.getDataSource().getConnection();
                PreparedStatement ps = connection.prepareStatement(query)) {
            ps.setQueryTimeout(5);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Workspace value = new Workspace();
                    value.setWorkspaceId(rs.getInt("WorkspaceID"));
                    value.setWorkspaceName(rs.getString("Name"));
                    value.setPin(rs.getString("Pin"));
                    value.setArchive(rs.getBoolean("Archived"));
                    result.add(value);
                }
            }
        } catch (Exception e) {
            SQLUtils.reportFailure(e);
            throw new IllegalStateException("Cannot load workspaces. Check the Server database configuration.");
        }
        return result;
    }

    @Override
    public boolean create(Workspace workspace) {
        boolean b = false;
        con = SQLUtils.getConnection();
        if (con != null) {
            try {
                String query = "INSERT INTO Workspaces (Name, Pin, Archived) VALUES (?, ?, ?)";
                try (PreparedStatement ps = con.prepareStatement(query, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, workspace.getWorkspaceName());
                    ps.setString(2, workspace.getPin());
                    ps.setBoolean(3, workspace.isArchive());
                    b = ps.executeUpdate() > 0;
                    if (b) {
                        try (ResultSet keys = ps.getGeneratedKeys()) {
                            if (!keys.next()) throw new java.sql.SQLException("Missing generated key");
                            workspace.setWorkspaceId(keys.getInt(1));
                        }
                    }
                }
            } catch (Exception e) {
                b = false;
                SQLUtils.reportFailure(e);
            } finally {
                SQLUtils.closeConnection(con);
            }
        }
        return b;
    }

    @Override
    public Workspace getByID(int t) {
        workspace = null;
        con = SQLUtils.getConnection();
        if (con != null) {
            try {
                String query = "SELECT * FROM Workspaces WHERE WorkspaceID = ?";
                try (PreparedStatement ps = con.prepareStatement(query)) {
                    ps.setInt(1, t);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            workspace = new Workspace();
                            workspace.setWorkspaceId(rs.getInt("WorkspaceID"));
                            workspace.setPin(rs.getString("Pin"));
                            workspace.setWorkspaceName(rs.getString("Name"));
                            workspace.setArchive(rs.getBoolean("Archived"));
                        }
                    }
                }
            } catch (Exception e) {
                SQLUtils.reportFailure(e);
            } finally {
                SQLUtils.closeConnection(con);
            }
        }
        return workspace;
    }

    @Override
    public boolean update(Workspace workspace) {
        boolean b = false;
        con = SQLUtils.getConnection();
        if (con != null) {
            try {
                String query = "UPDATE Workspaces SET Name = ?, Pin = ?, Archived = ? WHERE WorkspaceID = ?";
                try (PreparedStatement ps = con.prepareStatement(query)) {
                    ps.setString(1, workspace.getWorkspaceName());
                    ps.setString(2, workspace.getPin());
                    ps.setBoolean(3, workspace.isArchive());
                    ps.setInt(4, workspace.getWorkspaceId());
                    b = ps.executeUpdate() > 0;
                }
            } catch (Exception e) {
                SQLUtils.reportFailure(e);
            } finally {
                SQLUtils.closeConnection(con);
            }
        }
        return b;
    }

    @Override
    public boolean delete(int t) {
        boolean b = false;
        con = SQLUtils.getConnection();
        if (con != null) {
            try {
                String query = "UPDATE Workspaces SET Archived = 1 WHERE WorkspaceID = ?";
                try (PreparedStatement ps = con.prepareStatement(query)) {
                    ps.setInt(1, t);
                    b = ps.executeUpdate() > 0;
                }
            } catch (Exception e) {
                SQLUtils.reportFailure(e);
            } finally {
                SQLUtils.closeConnection(con);
            }
        }
        return b;
    }

}
