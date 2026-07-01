package membership;

import common.MemberInfo;
import common.Message;
import common.MessageType;
import java.net.DatagramSocket;
import java.net.DatagramPacket;
import java.net.InetAddress;
import java.io.IOException;
import java.io.ByteArrayOutputStream;
import java.io.ObjectOutputStream;
import java.io.ByteArrayInputStream;
import java.io.ObjectInputStream;
import java.util.List;

/**
 * 引荐人(Introducer)类
 * 在Gossip模式中作为新节点加入的初始联系点
 */
public class Introducer {
    private GossipMembershipService gossipService;
    private int port;
    
    public Introducer(String nodeId, int port) {
        this.port = port;
        this.gossipService = new GossipMembershipService(nodeId, true, null, 0, port);
    }
    
    /**
     * 启动引荐人服务
     */
    public void start() {
        gossipService.start();
        System.out.println("Introducer service started on port " + port);
    }
    
    /**
     * 停止引荐人服务
     */
    public void stop() {
        gossipService.stop();
        System.out.println("Introducer service stopped");
    }
    
    /**
     * 获取成员列表
     */
    public MembershipList getMembershipList() {
        return gossipService.getMembershipList();
    }
}