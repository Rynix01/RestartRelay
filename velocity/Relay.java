package net.rynix.relay;

import com.google.inject.Inject;
import com.velocitypowered.api.command.*;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.*;
import com.velocitypowered.api.event.player.*;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import com.velocitypowered.api.proxy.*;
import com.velocitypowered.api.proxy.messages.MinecraftChannelIdentifier;
import com.velocitypowered.api.proxy.server.RegisteredServer;
import com.velocitypowered.proxy.VelocityServer;
import com.velocitypowered.proxy.connection.client.*;
import com.velocitypowered.proxy.protocol.StateRegistry;
import com.velocitypowered.proxy.protocol.packet.*;
import java.io.*;
import java.lang.reflect.Field;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import net.kyori.adventure.nbt.*;
import net.kyori.adventure.text.Component;
import org.slf4j.Logger;
import static java.nio.charset.StandardCharsets.UTF_8;

public final class Relay implements SimpleCommand {
    private static final MinecraftChannelIdentifier CHANNEL = MinecraftChannelIdentifier.from("restartrelay:hold");
    private final ProxyServer proxy;
    private final Logger log;
    private final Path dir;
    private final Properties config = new Properties();
    private final Map<String,Run> runs = new ConcurrentHashMap<>();
    private Field nbt;
    private int timeout, batch, threshold;
    private String lang;

    @Inject public Relay(ProxyServer proxy, Logger log, @DataDirectory Path dir) {
        this.proxy=proxy; this.log=log; this.dir=dir;
    }

    @Subscribe public void start(ProxyInitializeEvent e) throws Exception {
        Files.createDirectories(dir);
        Path file=dir.resolve("relay.properties");
        try (var in=getClass().getResourceAsStream("/relay.properties")) {
            if (!Files.exists(file)) Files.copy(in,file);
        }
        try (var in=new InputStreamReader(getClass().getResourceAsStream("/relay.properties"),UTF_8);
             var local=Files.newBufferedReader(file)) {
            config.load(in); config.load(local);
        }
        lang=config.getProperty("language").equalsIgnoreCase("tr")?"tr":"en";
        timeout=number("timeout-seconds",30,1800);
        batch=number("returns-per-second",1,100);
        threshold=number("ready-pings",0,60);
        nbt=DialogShowPacket.class.getDeclaredField("nbt");
        nbt.setAccessible(true);
        proxy.getChannelRegistrar().register(CHANNEL);
        var commands=proxy.getCommandManager();
        var builder=commands.metaBuilder("restartrelay").plugin(this);
        if (!commands.hasCommand("rr")) builder.aliases("rr");
        commands.register(builder.build(),this);
        proxy.getScheduler().buildTask(this,this::tick).repeat(1,TimeUnit.SECONDS).schedule();
        log.info("RestartRelay ready | /restartrelay status");
    }
    private int number(String key,int low,int high) {
        return Math.clamp(Integer.parseInt(config.getProperty(key).trim()),low,high);
    }
    private String msg(String key,String server) {
        return config.getProperty(key+"."+lang).replace("{server}",server);
    }
    private String local(String en,String tr) { return lang.equals("tr")?tr:en; }
    private static String name(RegisteredServer server) { return server.getServerInfo().getName(); }

    private static final class Run {
        final RegisteredServer server;
        final long start=System.nanoTime();
        final Map<Player,byte[]> pending=new ConcurrentHashMap<>();
        final Set<ConnectedPlayer> switching=ConcurrentHashMap.newKeySet();
        final Queue<ConnectedPlayer> waiting=new ConcurrentLinkedQueue<>();
        volatile boolean offline, returning, pinging;
        volatile int healthy;
        int failed, refreshTicks;
        Run(RegisteredServer server) { this.server=server; }
        long seconds() { return TimeUnit.NANOSECONDS.toSeconds(System.nanoTime()-start); }
        String status() {
            return name(server)+" | "+seconds()+"s | pending="+(pending.size()+switching.size())+
                " waiting="+waiting.size()+" failed="+failed+" backend="+server.getPlayersConnected().size()+
                " | "+(returning?"RETURNING":offline?"RESTART "+healthy:"HOLD");
        }
    }

    @Override public boolean hasPermission(Invocation i) { return i.source().hasPermission("restartrelay.admin"); }
    @Override public List<String> suggest(Invocation i) {
        return i.arguments().length<2 ? List.of("start","status","finish","cancel") :
            proxy.getAllServers().stream().map(Relay::name).toList();
    }
    @Override public synchronized void execute(Invocation i) {
        String[] a=i.arguments();
        var source=i.source();
        if (a.length==1 && a[0].equalsIgnoreCase("status")) {
            if (runs.isEmpty()) source.sendMessage(Component.text(local("No active maintenance.","Aktif bakım yok.")));
            for (Run r:runs.values()) source.sendMessage(Component.text(r.status()));
            return;
        }
        var server=a.length==2?proxy.getServer(a[1]).orElse(null):null;
        if (server==null || !Set.of("start","finish","cancel").contains(a[0])) {
            source.sendMessage(Component.text("/rr start|finish|cancel <server>  /rr status")); return;
        }
        String id=name(server);
        Run run=runs.get(id);
        if (a[0].equals("start")) {
            if (run!=null) { source.sendMessage(Component.text(run.status())); return; }
            Run r=new Run(server);
            runs.put(id,r);
            for (Player p:server.getPlayersConnected()) prepare(r,p);
            log.info("Started by {} | {}",source,r.status());
            source.sendMessage(Component.text(local("Check /rr status before stopping ","Durdurmadan önce /rr status ile kontrol edin: ")+id));
        } else if (run==null) {
            source.sendMessage(Component.text(local("Not active: ","Bakımda değil: ")+id));
        } else {
            run.returning=true;
            log.info("{} requested for {}",a[0],id);
            source.sendMessage(Component.text(run.status()));
        }
    }

    @Subscribe public void guard(ServerPreConnectEvent e) {
        Run r=runs.get(name(e.getOriginalServer()));
        if (r!=null && !r.returning) {
            e.setResult(ServerPreConnectEvent.ServerResult.denied());
            e.getPlayer().sendMessage(Component.text(msg("wait",name(r.server))));
        }
    }
    private void prepare(Run r,Player p) {
        try {
            if (p.getProtocolVersion().getProtocol()<774) { r.failed++; return; }
            var connection=p.getCurrentServer().orElseThrow();
            if (!connection.getServer().equals(r.server)) return;
            long exp=System.currentTimeMillis()+30000;
            Mac mac=Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(((VelocityServer)proxy).getConfiguration().getForwardingSecret(),"HmacSHA256"));
            String sig=HexFormat.of().formatHex(mac.doFinal(("restartrelay:v1|"+p.getUniqueId()+"|"+exp).getBytes(UTF_8)));
            byte[] data=("{\"t\":\"hold\",\"exp\":"+exp+",\"sig\":\""+sig+"\"}").getBytes(UTF_8);
            r.pending.put(p,data);
            connection.sendPluginMessage(CHANNEL,data);
        } catch(Exception | LinkageError ex) {
            r.pending.remove(p); r.failed++; log.warn("Could not prepare {}",p.getUsername(),ex);
        }
    }
    @Subscribe public synchronized void ack(PluginMessageEvent e) {
        if (!CHANNEL.equals(e.getIdentifier())) return;
        e.setResult(PluginMessageEvent.ForwardResult.handled());
        if (!(e.getSource() instanceof ServerConnection sc) || !(e.getTarget() instanceof ConnectedPlayer p)) return;
        Run r=runs.get(name(sc.getServer()));
        if (r==null || r.returning || !Arrays.equals(r.pending.get(p),e.getData()) || r.pending.remove(p)==null) return;
        r.switching.add(p);
        var c=p.getConnection();
        c.eventLoop().execute(()->{
            try {
                if (p.getCurrentServer().orElse(null)!=sc ||
                    !(c.getActiveSessionHandler() instanceof ClientPlaySessionHandler handler)) {
                    r.switching.remove(p); return;
                }
                handler.doSwitch().whenCompleteAsync((unused,error)->{
                    if (error!=null || !p.isActive() || runs.get(name(r.server))!=r) {
                        r.switching.remove(p);
                        if (p.isActive()) p.disconnect(Component.text(msg("error",name(r.server))));
                        return;
                    }
                    show(p,r);
                    r.waiting.add(p);
                    r.switching.remove(p);
                },c.eventLoop());
            } catch(RuntimeException | LinkageError ex) {
                log.warn("Could not enter configuration",ex);
                r.switching.remove(p);
                p.disconnect(Component.text(msg("error",name(r.server))));
            }
        });
    }
    private static final String COPPER="#F39A58", IVORY="#F6EFDF", MUTED="#DFD8CA", TRACK="#726B61";

    private static CompoundBinaryTag text(String value,String color,boolean bold) {
        return CompoundBinaryTag.builder().putString("text",value).putString("color",color)
            .putBoolean("bold",bold).build();
    }

    private static CompoundBinaryTag line(CompoundBinaryTag... parts) {
        return CompoundBinaryTag.builder().putString("text","")
            .put("extra",ListBinaryTag.builder(BinaryTagTypes.COMPOUND).add(Arrays.asList(parts)).build()).build();
    }

    private static CompoundBinaryTag message(CompoundBinaryTag... parts) {
        return CompoundBinaryTag.builder().putString("type","minecraft:plain_message")
            .putInt("width",300).put("contents",line(parts)).build();
    }

    private static final CompoundBinaryTag MARK=mark();
    private static CompoundBinaryTag mark() {
        // Two offset relay arrows, drawn with the standard client font.
        var rows=ListBinaryTag.builder(BinaryTagTypes.COMPOUND);
        for (int i=0;i<7;i++) {
            int inset=3-Math.abs(3-i);
            rows.add(text("  ".repeat(inset)+"██    ",IVORY,false));
            rows.add(text("██"+"  ".repeat(3-inset)+(i==6?"":"\n"),COPPER,false));
        }
        return message(CompoundBinaryTag.builder().putString("text","").put("extra",rows.build()).build());
    }

    private CompoundBinaryTag waitingScreen(Run r) {
        String id=name(r.server);
        long elapsed=r.seconds();
        int healthy=r.healthy;
        boolean checking=r.offline && healthy>0 && threshold>0;
        String stage=r.returning?"return":checking?"checking":r.offline?"restart":"title";
        String hint=threshold==0?"manual":"wait";
        var title=line(text("Restart",IVORY,true),text("Relay",COPPER,true),
            text("   /   ","#B4AB9D",false),text(id.toUpperCase(Locale.ROOT),IVORY,false));
        var body=ListBinaryTag.builder(BinaryTagTypes.COMPOUND);
        body.add(MARK);
        body.add(message(text(msg(stage,id),IVORY,true)));
        // The moving highlight shows activity. Only successful readiness probes fill the strip.
        int width=23, cursor=(int)(elapsed%(2*(width-1)));
        if (cursor>=width) cursor=2*(width-1)-cursor;
        int amount=checking?Math.min(width,(width*healthy)/threshold):0;
        var strip=new ArrayList<CompoundBinaryTag>();
        for (int i=0;i<width;i++) {
            int distance=Math.abs(i-cursor);
            boolean lit=checking ? i<amount : distance<3;
            String color=lit ? COPPER : TRACK;
            strip.add(text("▌",color,false));
        }
        body.add(message(strip.toArray(CompoundBinaryTag[]::new)));
        body.add(message(text(msg(hint,id),MUTED,false)));
        String timer=String.format(Locale.ROOT,"%02d:%02d",elapsed/60,elapsed%60);
        var button=CompoundBinaryTag.builder().putInt("width",182)
            .put("label",line(text("● ",COPPER,false),text(msg("connected",id),IVORY,false),
                text("   |   ","#C6BCAF",false),text(timer,COPPER,true)))
            .put("tooltip",text(msg("tip",id),IVORY,false)).build();
        return CompoundBinaryTag.builder().putString("type","minecraft:notice").put("title",title)
            .putBoolean("can_close_with_escape",false).putString("after_action","none")
            .putBoolean("pause",false).put("body",body.build()).put("action",button).build();
    }

    private void show(ConnectedPlayer p,Run r) {
        show(p,waitingScreen(r));
    }

    private void show(ConnectedPlayer p,CompoundBinaryTag screen) {
        try {
            var packet=new DialogShowPacket(StateRegistry.CONFIG);
            nbt.set(packet,screen);
            p.getConnection().write(packet);
        } catch(Exception | LinkageError ex) { log.warn("Dialog unavailable",ex); }
    }
    @Subscribe public void quit(DisconnectEvent e) {
        for (Run r:runs.values()) {
            r.pending.remove(e.getPlayer()); r.switching.remove(e.getPlayer()); r.waiting.remove(e.getPlayer());
        }
    }
    private synchronized void tick() {
        for (Run r:runs.values()) {
            String id=name(r.server);
            if (!r.returning && r.seconds()>=timeout) {
                runs.remove(id,r);
                for (var p:r.waiting) p.disconnect(Component.text(msg("error",id)));
                for (var p:r.switching) p.disconnect(Component.text(msg("error",id)));
                log.warn("Timeout | {}",r.status()); continue;
            }
            if (!r.pending.isEmpty() && (r.seconds()>=6 || r.returning)) {
                r.failed+=r.pending.size(); r.pending.clear();
                log.warn("Missing backend acknowledgements. Check plugin and forwarding settings | {}",r.status());
            }
            if (!r.returning && threshold>0 && !r.pinging) {
                r.pinging=true;
                r.server.ping().orTimeout(3,TimeUnit.SECONDS).whenComplete((reply,error)->{
                    if (error!=null) { r.offline=true; r.healthy=0; }
                    else if (r.offline && ++r.healthy>=threshold) r.returning=true;
                    r.pinging=false;
                });
            }
            if (r.returning) {
                for (int i=0;i<batch;i++) {
                    var p=r.waiting.poll();
                    if (p==null) break;
                    release(r,p);
                }
                if (r.switching.isEmpty() && r.waiting.isEmpty() && r.pending.isEmpty()) {
                    runs.remove(id,r); log.info("Released | {}",r.status());
                }
            } else if (!r.waiting.isEmpty()) {
                // Build one immutable NBT payload per backend, regardless of the number of viewers.
                var screen=waitingScreen(r);
                boolean keepAlive=++r.refreshTicks%5==0;
                for (var p:r.waiting) p.getConnection().eventLoop().execute(()->{
                    if (!r.returning && runs.get(id)==r && p.isActive()
                            && p.getConnection().getState()==StateRegistry.CONFIG) {
                        if (keepAlive) p.sendKeepAlive();
                        show(p,screen);
                    }
                });
            }
        }
    }
    private void release(Run r,ConnectedPlayer p) {
        var c=p.getConnection();
        c.eventLoop().execute(()->{
            if (!p.isActive()) return;
            show(p,r);
            c.write(DialogClearPacket.INSTANCE);
            p.createConnectionRequest(r.server).connect().orTimeout(15,TimeUnit.SECONDS).whenComplete((result,error)->{
                if (error!=null || !result.isSuccessful()) {
                    log.warn("Return failed for {} on {}",p.getUsername(),name(r.server));
                    if (p.isActive() && p.getCurrentServer().isEmpty()) p.disconnect(Component.text(msg("error",name(r.server))));
                }
            });
        });
    }
}
