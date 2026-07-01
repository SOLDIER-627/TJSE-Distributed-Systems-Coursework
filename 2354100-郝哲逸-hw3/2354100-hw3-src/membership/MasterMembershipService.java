package membership;

import common.MemberInfo;
import common.Message;
import common.MessageType;
import common.MemberStatus;
import java.util.List;
import java.util.ArrayList;
import java.net.DatagramSocket;
import java.net.DatagramPacket;
import java.net.InetAddress;
import java.io.IOException;
import java.io.ByteArrayOutputStream;
import java.io.ObjectOutputStream;
import java.io.ByteArrayInputStream;
import java.io.ObjectInputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Master/Leader模式的组成员服务
 * 集中式管理，由Master节点维护全局成员列表
 */
public class MasterMembershipService {
    private MembershipList membershipList;
    private boolean isMaster;
    private String masterIp;
    private int masterPort;
    private int localPort;
    private DatagramSocket socket;
    private boolean running;
    private Thread receiverThread;
    private Thread heartbeatThread;
    private Thread failureDetectionThread;
    
    // 配置参数
    private static final int HEARTBEAT_INTERVAL = 1000;  // 心跳间隔(毫秒)
    private static final int FAILURE_TIMEOUT = 5000;    // 故障超时(毫秒)
    
    public MasterMembershipService(String nodeId, boolean isMaster, String masterIp, int masterPort, int localPort) {
        this.membershipList = new MembershipList(nodeId);
        this.isMaster = isMaster;
        this.masterIp = masterIp;
        this.masterPort = masterPort;
        this.localPort = localPort;
        
        try {
            this.socket = new DatagramSocket(localPort);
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
        
        // 启动消息接收线程
        receiverThread = new Thread(this::receiveMessages);
        receiverThread.start();
        
        if (isMaster) {
            // 启动故障检测线程
            failureDetectionThread = new Thread(this::detectFailures);
            failureDetectionThread.start();
            
            // 启动定期广播线程
            Thread broadcastThread = new Thread(this::broadcastMembershipPeriodically);
            broadcastThread.start();
        } else {
            // 启动心跳线程
            heartbeatThread = new Thread(this::sendHeartbeats);
            heartbeatThread.start();
            
            // 发送加入请求
            sendJoinRequest();
            System.out.println("Worker node started at port " + localPort);
        }
    }
    
    /**
     * 停止服务
     */
    public void stop() {
        running = false;
        
        if (!isMaster) {
            // 发送离开通知
            sendLeaveNotice();
        }
        
        if (socket != null && !socket.isClosed()) {
            socket.close();
        }
        
        if (receiverThread != null) {
            try {
                receiverThread.join(1000);
            } catch (InterruptedException e) {
                // Ignore
            }
        }
        
        if (heartbeatThread != null) {
            try {
                heartbeatThread.join(1000);
            } catch (InterruptedException e) {
                // Ignore
            }
        }
        
        if (failureDetectionThread != null) {
            try {
                failureDetectionThread.join(1000);
            } catch (InterruptedException e) {
                // Ignore
            }
        }
    }
    
    /**
     * 接收消息
     */
    private void receiveMessages() {
        byte[] buffer = new byte[65536];
        while (running) {
            try {
                if (socket == null) {
                    System.err.println("Socket is null, cannot receive packets");
                    break;
                }
                
                DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
                socket.receive(packet);
                
                Message message = deserializeMessage(packet.getData());
                handleMessage(message, packet.getAddress(), packet.getPort());
            } catch (IOException e) {
                if (running) {
                    System.err.println("IO异常: " + e.getMessage());
                }
                break;
            } catch (ClassNotFoundException e) {
                System.err.println("Class not found during deserialization: " + e.getMessage());
                e.printStackTrace();
            }
        }
    }
    
    /**
     * 处理接收到的消息
     */
    private void handleMessage(Message message, InetAddress senderAddress, int senderPort) {
        switch (message.getType()) {
            case JOIN_REQUEST:
                handleJoinRequest(message, senderAddress, senderPort);
                break;
            case HEARTBEAT:
                handleHeartbeat(message);
                break;
            case LEAVE_NOTICE:
                handleLeaveNotice(message);
                break;
            case MEMBERSHIP_LIST:
                handleMembershipList(message);
                break;
            default:
                // Ignore unknown message types
                break;
        }
    }
    
    /**
     * 处理加入请求（仅Master节点）
     */
    private void handleJoinRequest(Message message, InetAddress senderAddress, int senderPort) {
        if (!isMaster) return;
        
        MemberInfo newMember = new MemberInfo(message.getSenderId(), senderAddress.getHostAddress(), senderPort);
        membershipList.addMember(newMember);
        
        System.out.println("Node " + message.getSenderId() + " joined the group");
        
        // 广播成员列表更新
        broadcastMembershipList();
    }
    
    /**
     * 处理心跳消息（仅Master节点）
     */
    private void handleHeartbeat(Message message) {
        if (!isMaster) return;
        
        MemberInfo member = membershipList.getMember(message.getSenderId());
        if (member != null) {
            member.setTimestamp(System.currentTimeMillis());
            member.setStatus(MemberStatus.ALIVE);
            member.setIncarnation(message.getIncarnation());
        }
    }
    
    /**
     * 处理离开通知
     */
    private void handleLeaveNotice(Message message) {
        if (!isMaster) return;
        
        MemberInfo member = membershipList.getMember(message.getSenderId());
        if (member != null) {
            member.setStatus(MemberStatus.LEFT);
            member.setTimestamp(System.currentTimeMillis());
            // 增加版本号以确保状态更新能传播
            member.setIncarnation(member.getIncarnation() + 1);
            System.out.println("Node " + message.getSenderId() + " left the group");
            // 广播成员列表更新
            broadcastMembershipList();
        }
    }
    
    /**
     * 处理成员列表消息（仅Worker节点）
     */
    private void handleMembershipList(Message message) {
        if (isMaster) return;
        
        // System.out.println("Worker节点接收到成员列表更新");
        
        // 更新本地成员列表
        List<MemberInfo> members = (List<MemberInfo>) message.getData();
        if (members != null) {
            // 清空现有成员列表
            membershipList.clearAllMembers();
            
            // 添加所有新成员
            for (MemberInfo member : members) {
                membershipList.addMember(member);
            }
            
            // System.out.println("成员列表已更新，当前有" + members.size() + "个成员");
        }
    }
    
    /**
     * 发送加入请求（仅Worker节点）
     */
    private void sendJoinRequest() {
        if (isMaster) return;
        
        try {
            Message joinMessage = new Message(MessageType.JOIN_REQUEST, membershipList.getLocalNodeId(), null);
            sendMessage(joinMessage, InetAddress.getByName(masterIp), masterPort);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    /**
     * 发送心跳（仅Worker节点）
     */
    private void sendHeartbeats() {
        if (isMaster) return;
        
        while (running) {
            try {
                Message heartbeat = new Message(MessageType.HEARTBEAT, membershipList.getLocalNodeId(), null);
                heartbeat.setIncarnation(membershipList.getLocalIncarnation());
                // 只有在socket未关闭时才发送消息
                if (socket != null && !socket.isClosed()) {
                    sendMessage(heartbeat, InetAddress.getByName(masterIp), masterPort);
                }
                
                Thread.sleep(HEARTBEAT_INTERVAL); // 每2秒发送一次心跳
            } catch (Exception e) {
                if (running) {
                    e.printStackTrace();
                }
            }
        }
    }
    
    /**
     * 发送离开通知（仅Worker节点）
     */
    private void sendLeaveNotice() {
        if (isMaster) return;
        
        try {
            Message leaveMessage = new Message(MessageType.LEAVE_NOTICE, membershipList.getLocalNodeId(), null);
            // 更新本地节点状态
            MemberInfo localMember = membershipList.getMember(membershipList.getLocalNodeId());
            if (localMember != null) {
                localMember.setStatus(MemberStatus.LEFT);
                localMember.setTimestamp(System.currentTimeMillis());
                membershipList.updateLocalIncarnation();
                localMember.setIncarnation(membershipList.getLocalIncarnation());
            }
            
            // 只有在socket未关闭时才发送消息
            if (socket != null && !socket.isClosed()) {
                sendMessage(leaveMessage, InetAddress.getByName(masterIp), masterPort);
            }
        } catch (Exception e) {
            // 忽略关闭期间的异常
            if (running) {
                e.printStackTrace();
            }
        }
    }
    
    /**
     * 故障检测（仅Master节点）
     */
    private void detectFailures() {
        if (!isMaster) return;
        
        while (running) {
            try {
                long currentTime = System.currentTimeMillis();
                boolean listChanged = false;
                
                // 检查所有成员的心跳
                for (MemberInfo member : membershipList.getAllMembers()) {
                    // 跳过自己
                    if (member.getNodeId().equals(membershipList.getLocalNodeId())) {
                        continue;
                    }
                    
                    // 跳过已离开的节点（LEFT状态不需要检测）
                    if (member.getStatus() == MemberStatus.LEFT) {
                        continue;
                    }
                    
                    // 检查是否超时（10秒）
                    long timeSinceLastHeartbeat = currentTime - member.getTimestamp();
                    if (member.getStatus() == MemberStatus.ALIVE && 
                        timeSinceLastHeartbeat > FAILURE_TIMEOUT) {
                        
                        // 将状态从ALIVE改为SUSPECTED
                        member.setStatus(MemberStatus.SUSPECTED);
                        member.setTimestamp(currentTime);
                        // 增加版本号
                        member.setIncarnation(member.getIncarnation() + 1);
                        System.out.println("检测到节点 " + member.getNodeId() + " 心跳超时，标记为可疑");
                        listChanged = true;
                    }
                    // 如果已经是SUSPECTED状态并且超过更长时间，标记为DEAD
                    else if (member.getStatus() == MemberStatus.SUSPECTED && 
                             timeSinceLastHeartbeat > FAILURE_TIMEOUT) {
                        
                        member.setStatus(MemberStatus.DEAD);
                        member.setTimestamp(currentTime);
                        member.setIncarnation(member.getIncarnation() + 1);
                        System.out.println("节点 " + member.getNodeId() + " 确认死亡");
                        listChanged = true;
                    }
                }
                
                // 如果有成员状态改变，广播更新后的成员列表
                if (listChanged) {
                    broadcastMembershipList();
                }
                
                Thread.sleep(HEARTBEAT_INTERVAL);
            } catch (InterruptedException e) {
                if (running) {
                    e.printStackTrace();
                }
            }
        }
    }
    
    /**
     * 定期广播成员列表（仅Master节点）
     */
    private void broadcastMembershipPeriodically() {
        if (!isMaster) return;
        
        // 等待系统初始化完成
        try {
            Thread.sleep(2000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return;
        }
        
        while (running) {
            try {
                broadcastMembershipList();
                Thread.sleep(3000); // 每3秒广播一次
            } catch (InterruptedException e) {
                if (running) {
                    e.printStackTrace();
                }
                break;
            }
        }
    }
    
    /**
     * 广播成员列表（仅Master节点）
     */
    private void broadcastMembershipList() {
        if (!isMaster) return;
        
        List<MemberInfo> members = membershipList.getAllMembers();
        Message listMessage = new Message(MessageType.MEMBERSHIP_LIST, membershipList.getLocalNodeId(), members);
        
        // 发送给所有成员
        for (MemberInfo member : members) {
            if (!member.getNodeId().equals(membershipList.getLocalNodeId())) {
                try {
                    // 只有在socket未关闭时才发送消息
                    if (socket != null && !socket.isClosed()) {
                        sendMessage(listMessage, InetAddress.getByName(member.getIp()), member.getPort());
                    }
                } catch (Exception e) {
                    // 忽略关闭期间的异常
                    if (running) {
                        System.err.println("Failed to send message to " + member.getNodeId() + ": " + e.getMessage());
                    }
                }
            }
        }
    }
    
    /**
     * 发送消息
     */
    private void sendMessage(Message message, InetAddress address, int port) throws IOException {
        // 检查socket是否已关闭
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
    
    /**
     * 检测节点故障
     */
    public void detectNodeFailure(String nodeId) {
        if (!isMaster) return;
        
        MemberInfo member = membershipList.getMember(nodeId);
        if (member != null) {
            long currentTime = System.currentTimeMillis();
            // 如果超过10秒没有收到心跳，则认为节点故障
            if ((currentTime - member.getTimestamp()) > FAILURE_TIMEOUT) {
                member.setStatus(MemberStatus.DEAD);
                System.out.println("检测到节点 " + nodeId + " 故障");
                // 广播成员列表更新
                broadcastMembershipList();
            }
        }
    }
}