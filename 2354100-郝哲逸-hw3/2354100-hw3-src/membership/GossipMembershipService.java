package membership;

import common.MemberInfo;
import common.Message;
import common.MessageType;
import common.MemberStatus;
import java.util.*;
import java.net.DatagramSocket;
import java.net.DatagramPacket;
import java.net.InetAddress;
import java.io.*;

/**
 * 简化的Gossip协议组成员服务
 */
public class GossipMembershipService {
    private MembershipList membershipList;
    private boolean isIntroducer;
    private String introducerIp;
    private int introducerPort;
    private int localPort;
    private DatagramSocket socket;
    private volatile boolean running = false;
    private Thread receiverThread;
    private Thread gossipThread;
    private Random random = new Random();
    
    // 配置参数
    private static final int GOSSIP_INTERVAL = 1000;    // Gossip间隔
    private static final int FAILURE_TIMEOUT = 5000;   // 故障超时
    private static final int GOSSIP_FANOUT = 3;         // 每次传播的节点数
    
    public GossipMembershipService(String nodeId, boolean isIntroducer, String introducerIp, int introducerPort, int localPort) {
        this.membershipList = new MembershipList(nodeId);
        this.isIntroducer = isIntroducer;
        this.introducerIp = introducerIp;
        this.introducerPort = introducerPort;
        this.localPort = localPort;
        
        try {
            this.socket = new DatagramSocket(localPort);
            this.socket.setSoTimeout(1000); // 设置超时，避免阻塞
        } catch (Exception e) {
            System.err.println("无法绑定到端口 " + localPort + ": " + e.getMessage());
        }
    }
    
    /**
     * 启动服务
     */
    public void start() {
        if (socket == null) {
            System.err.println("Socket未初始化，无法启动服务");
            return;
        }
        
        running = true;
        
        // 初始化本地成员
        initializeLocalMember();
        
        // 启动接收线程
        receiverThread = new Thread(this::receiveMessages);
        receiverThread.setDaemon(true);
        receiverThread.start();
        
        if (!isIntroducer) {
            // 向引荐人发送加入请求
            sendJoinRequest();
            System.out.println("节点 " + membershipList.getLocalNodeId() + " 正在加入网络...");
        } else {
            System.out.println("引荐人节点 " + membershipList.getLocalNodeId() + " 已启动");
        }
        
        // 启动Gossip线程
        gossipThread = new Thread(this::gossipLoop);
        gossipThread.setDaemon(true);
        gossipThread.start();
        
        System.out.println("Gossip服务启动成功: " + membershipList.getLocalNodeId() + " 端口: " + localPort);
    }
    
    /**
     * 初始化本地成员信息
     */
    private void initializeLocalMember() {
        MemberInfo self = new MemberInfo(membershipList.getLocalNodeId(), "localhost", localPort);
        self.setStatus(MemberStatus.ALIVE);
        self.setTimestamp(System.currentTimeMillis());
        self.setIncarnation(membershipList.getLocalIncarnation());
        membershipList.addMember(self);
    }
    
    /**
     * 停止服务
     */
    public void stop() {
        running = false;
        
        // 标记自己为离开
        MemberInfo self = membershipList.getMember(membershipList.getLocalNodeId());
        if (self != null) {
            self.setStatus(MemberStatus.LEFT);
            self.setTimestamp(System.currentTimeMillis());
            self.setIncarnation(self.getIncarnation() + 1);
            
            // 广播离开消息
            try {
                broadcastGossip();
            } catch (IOException e) {
                System.err.println("广播离开消息失败: " + e.getMessage());
            }
        }
        
        if (socket != null && !socket.isClosed()) {
            socket.close();
        }
        
        System.out.println("Gossip服务已停止: " + membershipList.getLocalNodeId());
    }
    
    /**
     * 接收消息循环
     */
    private void receiveMessages() {
        byte[] buffer = new byte[65536];
        
        while (running) {
            try {
                DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                socket.receive(packet);
                
                // 处理消息
                processIncomingPacket(packet);
                
            } catch (java.net.SocketTimeoutException e) {
                // 超时正常，继续循环
                continue;
            } catch (IOException e) {
                if (running) {
                    System.err.println("接收消息错误: " + e.getMessage());
                }
            }
        }
    }
    
    /**
     * 处理接收到的数据包
     */
    private void processIncomingPacket(DatagramPacket packet) {
        try {
            Message message = deserializeMessage(packet.getData());
            if (message != null) {
                handleMessage(message, packet.getAddress(), packet.getPort());
            }
        } catch (Exception e) {
            System.err.println("处理消息失败: " + e.getMessage());
        }
    }
    
    /**
     * 处理消息
     */
    private void handleMessage(Message message, InetAddress senderAddress, int senderPort) {
        switch (message.getType()) {
            case JOIN_REQUEST:
                handleJoinRequest(message, senderAddress, senderPort);
                break;
            case JOIN_RESPONSE:
                handleJoinResponse(message);
                break;
            case GOSSIP:
                handleGossip(message);
                break;
            default:
                System.err.println("未知消息类型: " + message.getType());
        }
    }
    
    /**
     * 处理加入请求
     */
    private void handleJoinRequest(Message message, InetAddress senderAddress, int senderPort) {
        if (!isIntroducer) {
            return; // 只有引荐人才处理加入请求
        }
        
        System.out.println("收到节点 " + message.getSenderId() + " 的加入请求");
        
        // 创建新成员
        MemberInfo newMember = new MemberInfo(message.getSenderId(), 
                                            senderAddress.getHostAddress(), 
                                            senderPort);
        newMember.setStatus(MemberStatus.ALIVE);
        newMember.setTimestamp(System.currentTimeMillis());
        newMember.setIncarnation(System.currentTimeMillis());
        
        // 添加到成员列表
        membershipList.addMember(newMember);
        
        // 发送当前成员列表作为响应
        List<MemberInfo> currentMembers = membershipList.getAllMembers();
        Message response = new Message(MessageType.JOIN_RESPONSE, 
                                     membershipList.getLocalNodeId(), 
                                     currentMembers);
        
        try {
            sendMessage(response, senderAddress, senderPort);
            System.out.println("已向 " + message.getSenderId() + " 发送成员列表");
        } catch (IOException e) {
            System.err.println("发送加入响应失败: " + e.getMessage());
        }
    }
    
    /**
     * 处理加入响应
     */
    private void handleJoinResponse(Message message) {
        System.out.println("收到引荐人发来的成员列表");
        
        List<MemberInfo> members = (List<MemberInfo>) message.getData();
        if (members != null) {
            // 更新本地成员列表
            for (MemberInfo member : members) {
                membershipList.addMember(member);
            }
            System.out.println("成员列表已更新，共 " + membershipList.getMemberCount() + " 个成员");
        }
    }
    
    /**
     * 处理Gossip消息
     */
    private void handleGossip(Message message) {
        List<MemberInfo> receivedMembers = (List<MemberInfo>) message.getData();
        boolean listChanged = false;
        
        for (MemberInfo receivedMember : receivedMembers) {
            MemberInfo localMember = membershipList.getMember(receivedMember.getNodeId());
            
            if (localMember == null) {
                // 新成员
                membershipList.addMember(receivedMember);
                listChanged = true;
            } else {
                // 比较版本号，接受更新的信息
                if (receivedMember.getIncarnation() > localMember.getIncarnation() ||
                    (receivedMember.getIncarnation() == localMember.getIncarnation() && 
                     receivedMember.getTimestamp() > localMember.getTimestamp())) {
                    
                    // 更新成员信息
                    localMember.setStatus(receivedMember.getStatus());
                    localMember.setTimestamp(receivedMember.getTimestamp());
                    localMember.setIncarnation(receivedMember.getIncarnation());
                    localMember.setIp(receivedMember.getIp());
                    localMember.setPort(receivedMember.getPort());
                    listChanged = true;
                }
            }
        }
    }
    
    /**
     * 发送加入请求
     */
    private void sendJoinRequest() {
        try {
            Message joinMessage = new Message(MessageType.JOIN_REQUEST, 
                                            membershipList.getLocalNodeId(), 
                                            null);
            sendMessage(joinMessage, InetAddress.getByName(introducerIp), introducerPort);
        } catch (Exception e) {
            // 忽略发送加入请求的异常
        }
    }
    
    /**
     * Gossip循环
     */
    private void gossipLoop() {
        while (running) {
            try {
                // 更新自己的时间戳
                MemberInfo self = membershipList.getMember(membershipList.getLocalNodeId());
                if (self != null) {
                    self.setTimestamp(System.currentTimeMillis());
                }
                
                // 执行Gossip
                try {
                    broadcastGossip();
                } catch (IOException e) {
                    // 忽略Gossip广播异常
                }
                
                Thread.sleep(GOSSIP_INTERVAL);
            } catch (InterruptedException e) {
                if (running) {
                    // 忽略中断异常
                }
                break;
            }
        }
    }
    
    /**
     * 广播Gossip消息
     */
    private void broadcastGossip() throws IOException {
        List<MemberInfo> members = membershipList.getAllMembers();
        Message gossipMessage = new Message(MessageType.GOSSIP, 
                                          membershipList.getLocalNodeId(), 
                                          members);
        
        // 随机选择节点进行传播
        List<MemberInfo> aliveMembers = membershipList.getAliveMembers();
        aliveMembers.removeIf(m -> m.getNodeId().equals(membershipList.getLocalNodeId()));
        
        if (aliveMembers.isEmpty()) return;
        
        int fanout = Math.min(GOSSIP_FANOUT, aliveMembers.size());
        Collections.shuffle(aliveMembers);
        
        for (int i = 0; i < fanout; i++) {
            MemberInfo target = aliveMembers.get(i);
            try {
                sendMessage(gossipMessage, InetAddress.getByName(target.getIp()), target.getPort());
            } catch (Exception e) {
                System.err.println("向 " + target.getNodeId() + " 发送Gossip消息失败: " + e.getMessage());
            }
        }
    }
    
    /**
     * 故障检测
     */
    public void detectFailures() {
        long currentTime = System.currentTimeMillis();
        boolean listChanged = false;
        
        for (MemberInfo member : membershipList.getAllMembers()) {
            // 跳过自己
            if (member.getNodeId().equals(membershipList.getLocalNodeId())) {
                continue;
            }
            
            // 检查ALIVE状态的节点是否超时
            if (member.getStatus() == MemberStatus.ALIVE && 
                (currentTime - member.getTimestamp()) > FAILURE_TIMEOUT) {
                
                member.setStatus(MemberStatus.DEAD);
                member.setTimestamp(currentTime);
                member.setIncarnation(member.getIncarnation() + 1);
                System.out.println("检测到节点 " + member.getNodeId() + " 故障"); // 添加必要的日志
                listChanged = true;
            }
        }
        
        // 如果有变化，广播更新
        if (listChanged) {
            try {
                broadcastGossip();
            } catch (IOException e) {
                System.err.println("广播故障检测结果失败: " + e.getMessage());
            }
        }
    }
    
    /**
     * 发送消息
     */
    private void sendMessage(Message message, InetAddress address, int port) throws IOException {
        if (socket == null || socket.isClosed()) {
            return;
        }
        
        byte[] data = serializeMessage(message);
        DatagramPacket packet = new DatagramPacket(data, data.length, address, port);
        socket.send(packet);
    }
    
    /**
     * 序列化消息
     */
    private byte[] serializeMessage(Message message) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ObjectOutputStream oos = new ObjectOutputStream(baos);
        oos.writeObject(message);
        return baos.toByteArray();
    }
    
    /**
     * 反序列化消息
     */
    private Message deserializeMessage(byte[] data) throws IOException, ClassNotFoundException {
        ByteArrayInputStream bais = new ByteArrayInputStream(data);
        ObjectInputStream ois = new ObjectInputStream(bais);
        return (Message) ois.readObject();
    }
    
    /**
     * 获取成员列表
     */
    public MembershipList getMembershipList() {
        return membershipList;
    }
}