package net.omnessempire.skyblock.data;

import java.util.List;

/** Schema shared by SQLite and MySQL. S = short text key, T = longer text, L = 64 bit integer, D = double. */
public enum Table {
    ISLANDS(true, 1, "id S,owner S,name T,type S,skin S,status S,garden S,grid L,locked L,revision L,created L,coins L,coins_reserved L,xp_total L,xp_saldo L,xp_reserved L,"
            + "skin_at L,worth L,spawners L,home_x D,home_y D,home_z D,home_yaw D,home_pitch D,home_set L", "UNIQUE(grid)"),
    MEMBERS(true, 2, "island S,player S,name S,role S,seen L", "UNIQUE(player)"),
    PERMISSIONS(true, 2, "island S,perm S,allowed L", null),
    BANS(true, 2, "island S,player S,name S", null),
    WARPS(true, 2, "island S,name S,x D,y D,z D,yaw D,pitch D,open L", null),
    UPGRADES(true, 2, "island S,upgrade S,level L", null),
    STOCK(true, 2, "island S,item S,amount L,reserved L", null),
    COUNTERS(true, 2, "island S,counter K,value L", null),
    PROGRESS(true, 2, "island S,objective K,value L", null),
    CLAIMS(true, 2, "island S,claim K,at L", null),
    PLOTS(true, 2, "island S,plot S,state S,crop S,previous S,revision L,job S", null),
    LICENSES(true, 2, "island S,crop S,owned L", null),
    SKINS(true, 2, "island S,skin S,owned L", null),
    ORDERS(true, 2, "island S,order_id S,at L,day L,times L", null),
    TOOLS(true, 2, "island S,player S,serial L,issued L,mode L,harvests L,coverage L,bounty L,insight L,insight_count L", null),
    MAIL(true, 2, "island S,mail S,player S,item S,amount L", null),
    /** Finished operations. The primary key makes every request take effect at most once. */
    OPERATIONS(false, 1, "id S,island S,kind S,actor S,at L", null),
    LEDGER(false, 2, "op S,seq L,island S,actor S,currency S,amount L,reason T,at L", null),
    JOBS(false, 1, "id S,island S,kind S,target S,detail S,state S,coins L,materials T,created L,updated L", null),
    LOCATIONS(false, 1, "grid L,state S,island S", null),
    PLAYERS(false, 1, "id S,name S,lang S,chat L,track S", null),
    HISTORY(false, 1, "id S,owner S,kind S,at L", null),
    AUDIT(false, 1, "id S,actor S,action T,at L", null),
    // Schema 3. Coordinates are "WORLD_KIND:x:y:z".
    /** Spawner species an island may buy, place and run. */
    UNLOCKS(true, 2, "island S,species S,source S,at L", null),
    SPAWNER_BLOCKS(true, 2, "island S,spot S,species S,amount L,code S", null),
    CUBES(true, 2, "island S,cube S,spot S,side L,quality L,tempo L,placed L", null),
    CUBE_ITEMS(true, 3, "island S,cube S,item S,amount L", null),
    /** Personal and independent of islands. */
    WALLETS(false, 1, "player S,coins L,earned L", null),
    WALLET_LOG(false, 2, "op S,seq L,player S,amount L,balance L,reason T,at L", null),
    FIRSTS(false, 2, "player S,challenge S,at L", null),
    WEAPONS(false, 2, "player S,weapon S,grade L,serial L,enchants T", null),
    /** Paid special items on their way to a player. */
    DELIVERIES(false, 1, "id S,player S,species S,amount L,at L", null);

    public final boolean island;
    public final int keys;
    public final List<String> columns, types;
    public final String extra;

    Table(boolean island, int keys, String spec, String extra) {
        this.island = island; this.keys = keys; this.extra = extra;
        columns = java.util.Arrays.stream(spec.split(",")).map(s -> s.split(" ")[0]).toList();
        types = java.util.Arrays.stream(spec.split(",")).map(s -> s.split(" ")[1]).toList();
    }

    public String sql() { return "osb_" + name().toLowerCase(java.util.Locale.ROOT); }

    public String create(boolean mysql) {
        StringBuilder b = new StringBuilder("CREATE TABLE IF NOT EXISTS ").append(sql()).append(" (");
        for (int i = 0; i < columns.size(); i++) {
            b.append(columns.get(i)).append(' ').append(switch (types.get(i)) {
                case "S" -> mysql ? "VARCHAR(64)" : "TEXT";
                case "K" -> mysql ? "VARCHAR(190)" : "TEXT";
                case "T" -> mysql ? "VARCHAR(2000)" : "TEXT";
                case "L" -> mysql ? "BIGINT" : "INTEGER";
                default -> mysql ? "DOUBLE" : "REAL";
            }).append(i < keys ? " NOT NULL," : ",");
        }
        b.append("PRIMARY KEY (").append(String.join(",", columns.subList(0, keys))).append(")");
        if (extra != null) b.append(",").append(extra);
        if (island && this != ISLANDS) b.append(",FOREIGN KEY (island) REFERENCES osb_islands(id) ON DELETE CASCADE");
        b.append(")");
        if (mysql) b.append(" ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin");
        return b.toString();
    }

    public String insert() {
        return "INSERT INTO " + sql() + " (" + String.join(",", columns) + ") VALUES (" + "?,".repeat(columns.size() - 1) + "?)";
    }

    public String update() {
        return "UPDATE " + sql() + " SET " + String.join(",", columns.subList(keys, columns.size()).stream().map(c -> c + "=?").toList()) + " WHERE " + where();
    }

    public String delete() { return "DELETE FROM " + sql() + " WHERE " + where(); }

    private String where() { return String.join(" AND ", columns.subList(0, keys).stream().map(c -> c + "=?").toList()); }
}
