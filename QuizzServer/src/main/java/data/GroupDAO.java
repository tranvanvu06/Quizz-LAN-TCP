package data;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.SQLException;
import java.util.ArrayList;
import model.Group;
import java.sql.Timestamp;
import utils.SQLUtils;

public class GroupDAO implements interfaceDAO<Group> {
    private ArrayList<Group> list;
    private Group group;
    Connection con;

    public ArrayList<Group> getAllGroupInWorkSpace(int workspaceId) {
        ArrayList<Group> result=new ArrayList<>();
        try (Connection connection=SQLUtils.getDataSource().getConnection();
             PreparedStatement ps=connection.prepareStatement("SELECT * FROM SGroups WHERE WorkspaceID=? AND Archived=0 ORDER BY GroupID")) {
            ps.setInt(1,workspaceId); ps.setQueryTimeout(5);
            try (ResultSet rs=ps.executeQuery()) { while(rs.next()) result.add(new Group(rs.getInt("GroupID"),rs.getInt("WorkspaceID"),rs.getString("GroupName"),rs.getTimestamp("DateCreated").toLocalDateTime(),rs.getBoolean("Archived"))); }
        } catch(Exception failure) { SQLUtils.reportFailure(failure);throw new IllegalStateException("Không tải được dữ liệu của workspace/môn. Kiểm tra database."); }
        return result;
    }

    @Override
    public ArrayList<Group> getAll() {
        list = new ArrayList<Group>();
        con = SQLUtils.getConnection();
        if (con != null) {
            try {
                String query = "SELECT * FROM SGroups WHERE Archived = 0";
                try (PreparedStatement ps = con.prepareStatement(query)) {
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            group = new Group();
                            group.setGroupId(rs.getInt("GroupID"));
                            group.setWorkspaceId(rs.getInt("WorkspaceID"));
                            group.setGroupName(rs.getString("GroupName"));
                            group.setCreateDate(rs.getTimestamp("DateCreated").toLocalDateTime());
                            group.setArchive(rs.getBoolean("Archived"));
                            list.add(group);
                        }
                    }
                }
            } catch (SQLException e) {
                SQLUtils.reportFailure(e);
            } finally {
                SQLUtils.closeConnection(con);
            }
        }
        return list;
    }

    @Override
    public boolean create(Group group) {
        boolean b = false;
        con = SQLUtils.getConnection();
        if (con != null) {
            try {
                String query = "INSERT INTO SGroups (GroupName, DateCreated, Archived, WorkspaceID) VALUES (?, ?, ?, ?)";
                try (PreparedStatement ps = con.prepareStatement(query, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, group.getGroupName());
                    ps.setTimestamp(2, Timestamp.valueOf(group.getCreateDate()));
                    ps.setBoolean(3, group.isArchive());
                    ps.setInt(4, group.getWorkspaceId());
                    b = ps.executeUpdate() > 0;
                    if (b) {
                        try (ResultSet keys = ps.getGeneratedKeys()) {
                            if (!keys.next()) throw new java.sql.SQLException("Missing generated key");
                            group.setGroupId(keys.getInt(1));
                        }
                    }
                }
            } catch (SQLException e) {
                b = false;
                SQLUtils.reportFailure(e);
            } finally {
                SQLUtils.closeConnection(con);
            }
        }
        return b;
    }

    @Override
    public Group getByID(int t) {
        group = null;
        con = SQLUtils.getConnection();
        group = null;
        if (con != null) {
            try {
                String query = "SELECT * FROM SGroups WHERE GroupID = ?";
                try (PreparedStatement ps = con.prepareStatement(query)) {
                    ps.setInt(1, t);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            group = new Group();
                            group.setGroupId(rs.getInt("GroupID"));
                            group.setWorkspaceId(rs.getInt("WorkspaceID"));
                            group.setGroupName(rs.getString("GroupName"));
                            group.setCreateDate(rs.getTimestamp("DateCreated").toLocalDateTime());
                            group.setArchive(rs.getBoolean("Archived"));
                        }
                    }
                }
            } catch (SQLException e) {
                SQLUtils.reportFailure(e);
            } finally {
                SQLUtils.closeConnection(con);
            }
        }
        return group;
    }

    @Override
    public boolean update(Group group) {
        boolean b = false;
        con = SQLUtils.getConnection();
        if (con != null) {
            try {
                String query = "UPDATE SGroups SET GroupName = ?, DateCreated = ?, Archived = ?, WorkspaceID = ? WHERE GroupID = ? AND Archived=0";
                try (PreparedStatement ps = con.prepareStatement(query)) {
                    ps.setString(1, group.getGroupName());
                    ps.setTimestamp(2, Timestamp.valueOf(group.getCreateDate()));
                    ps.setBoolean(3, group.isArchive());
                    ps.setInt(4, group.getWorkspaceId());
                    ps.setInt(5, group.getGroupId());
                    b = ps.executeUpdate() > 0;
                }
            } catch (SQLException e) {
                SQLUtils.reportFailure(e);
            } finally {
                SQLUtils.closeConnection(con);
            }
        }
        return b;
    }

    @Override
    public boolean delete(int id) {return CatalogArchive.archive(true,id);}

    public CatalogArchive.Outcome archiveExpected(Connection connection,int id,int workspace,String name)throws Exception {
        return CatalogArchive.archiveExpected(connection,true,id,workspace,name);
    }
}
