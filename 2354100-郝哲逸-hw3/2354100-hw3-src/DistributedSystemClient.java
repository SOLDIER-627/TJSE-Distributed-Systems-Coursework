 import client.Client;
 import common.MemberInfo;
 import common.MemberStatus;
 import membership.MembershipList;
 import storage.StorageNode;
import membership.GossipMembershipService;
import membership.MasterMembershipService;
import membership.Introducer;
import common.Student;
import dataprocessing.DataProcessor;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 分布式系统客户端
 * 集成数据处理、成员管理和查询功能
 */
public class DistributedSystemClient {
    private static final int NUM_STORAGE_NODES = 5; // 5个存储节点
    private static final int MASTER_PORT = 4999;    // 4999
    private static final int START_PORT = 5001;  // 成员服务端口从5001开始
    private static final int DATA_START_PORT = 6001; // 数据服务端口从6001开始
    private static final String MASTER_IP = "localhost";
    
    // 存储节点和成员服务
    private List<StorageNode> storageNodes;
    private MasterMembershipService[] masterServices;
    private GossipMembershipService[] gossipServices;
    private Introducer introducer;
    private Thread[] serviceThreads;
    private Client client;
    private Scanner scanner;
    private boolean isMasterMode = true;
    private int nextNodeId = NUM_STORAGE_NODES + 1;
    private int nextPort = START_PORT + NUM_STORAGE_NODES;
    private int nextDataPort = DATA_START_PORT + NUM_STORAGE_NODES;
    
    public static void main(String[] args) {
        DistributedSystemClient app = new DistributedSystemClient();
        app.run();
    }
    
    public DistributedSystemClient() {
        this.scanner = new Scanner(System.in);
        this.client = new Client();
        this.storageNodes = new ArrayList<>();
    }
    
    public void run() {
        System.out.println("=========================================");
        System.out.println("    分布式组成员服务系统客户端");
        System.out.println("=========================================");
        
        // 选择实现方式
        selectImplementation();
        
        // 初始化系统
        initializeSystem();
        
        // 等待系统稳定
        waitForSystemStabilization();
        
        // 分发数据
        distributeData();
        
        // 进入主循环
        mainLoop();
        
        // 清理资源
        cleanup();
        
        System.out.println("系统已关闭");
    }
    
    /**
     * 选择实现方式
     */
    private void selectImplementation() {
        System.out.println("\n请选择成员管理实现方式：");
        System.out.println("1. Master/Leader 模式");
        System.out.println("2. Gossip 协议模式");
        System.out.print("请输入选择 (1 或 2): ");
        
        int choice = scanner.nextInt();
        scanner.nextLine(); // 消费换行符
        
        isMasterMode = (choice == 1);
        System.out.println("已选择: " + (isMasterMode ? "Master/Leader 模式" : "Gossip 协议模式"));
    }
    
    /**
     * 初始化系统
     */
    private void initializeSystem() {
        System.out.println("\n正在初始化系统...");
        
        if (isMasterMode) {
            initializeMasterMode();
        } else {
            initializeGossipMode();
        }
    }
    
    /**
     * 初始化Master模式
     */
    private void initializeMasterMode() {
        MasterMembershipService masterService = null;
        // 创建Master节点
        try {
            masterService = new MasterMembershipService(
                "master-node", true, MASTER_IP, MASTER_PORT, MASTER_PORT);
            masterService.start();
            System.out.println("Master节点已启动，端口: " + MASTER_PORT);
        } catch (Exception e) {
            System.err.println("Master节点启动失败: " + e.getMessage());
            // 尝试使用其他端口
            try {
                masterService = new MasterMembershipService(
                    "master-node", true, MASTER_IP, MASTER_PORT + 100, MASTER_PORT + 100);
                masterService.start();
                System.out.println("Master节点已启动，端口: " + (MASTER_PORT + 100));
            } catch (Exception e2) {
                System.err.println("Master节点启动仍然失败: " + e2.getMessage());
                return;
            }
        }
        
        // 初始化数组
        masterServices = new MasterMembershipService[NUM_STORAGE_NODES];
        serviceThreads = new Thread[NUM_STORAGE_NODES];
        
        // 创建工作节点
        for (int i = 0; i < NUM_STORAGE_NODES; i++) {
            final int nodeId = i + 1;
            final int port = START_PORT + i;
            
            // 创建存储节点
            StorageNode storageNode = new StorageNode(nodeId);
            storageNodes.add(storageNode);
            client.addStorageNode(nodeId, storageNode);
            
            // 创建成员服务
            try {
                masterServices[i] = new MasterMembershipService(
                    "worker-" + nodeId, false, MASTER_IP, MASTER_PORT, port);
                
                final MasterMembershipService service = masterServices[i];
                final StorageNode node = storageNode;
                
                serviceThreads[i] = new Thread(() -> {
                    service.start();
                    startStorageNodeDaemon(nodeId, node);
                });
                
                serviceThreads[i].start();
                System.out.println("工作节点" + nodeId + "已启动，端口: " + port);
            } catch (Exception e) {
                System.err.println("工作节点" + nodeId + "启动失败: " + e.getMessage());
            }
        }
    }
    
    /**
     * 初始化Gossip模式
     */
    private void initializeGossipMode() {
        // 创建Introducer节点
        try {
            introducer = new Introducer("introducer-node", MASTER_PORT);
            introducer.start();
            System.out.println("Introducer节点已启动，端口: " + MASTER_PORT);
        } catch (Exception e) {
            System.err.println("Introducer节点启动失败: " + e.getMessage());
            // 尝试使用其他端口
            try {
                introducer = new Introducer("introducer-node", MASTER_PORT + 100);
                introducer.start();
                System.out.println("Introducer节点已启动，端口: " + (MASTER_PORT + 100));
            } catch (Exception e2) {
                System.err.println("Introducer节点启动仍然失败: " + e2.getMessage());
                return;
            }
        }
        
        // 初始化数组
        gossipServices = new GossipMembershipService[NUM_STORAGE_NODES];
        serviceThreads = new Thread[NUM_STORAGE_NODES];
        
        // 创建Gossip节点
        for (int i = 0; i < NUM_STORAGE_NODES; i++) {
            final int nodeId = i + 1;
            final int port = START_PORT + i;
            
            // 创建存储节点
            StorageNode storageNode = new StorageNode(nodeId);
            storageNodes.add(storageNode);
            client.addStorageNode(nodeId, storageNode);
            
            // 创建成员服务
            try {
                gossipServices[i] = new GossipMembershipService(
                    "gossip-node-" + nodeId, false, MASTER_IP, MASTER_PORT, port);
                
                final GossipMembershipService service = gossipServices[i];
                final StorageNode node = storageNode;
                
                serviceThreads[i] = new Thread(() -> {
                    service.start();
                    startStorageNodeDaemon(nodeId, node);
                });
                
                serviceThreads[i].start();
                System.out.println("Gossip节点" + nodeId + "已启动，端口: " + port);
            } catch (Exception e) {
                System.err.println("Gossip节点" + nodeId + "启动失败: " + e.getMessage());
            }
        }
    }
    
    /**
     * 等待系统稳定
     */
    private void waitForSystemStabilization() {
        try {
            Thread.sleep(isMasterMode ? 3000 : 5000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
    
    /**
     * 分发数据
     */
    private void distributeData() {
        System.out.println("\n=== 数据分发阶段 ===");
        client.distributeDataBlocks(NUM_STORAGE_NODES);

        // 显示节点状态
        showNodeStatus();
    }
    
    /**
     * 显示菜单
     */
    private void showMenu() {
        System.out.println("\n=== 分布式系统操作菜单 ===");
        System.out.println("1. 正常节点加入");
        System.out.println("2. 节点主动离开");
        System.out.println("3. 节点崩溃故障");
        System.out.println("4. 查看所有节点状态");
        System.out.println("5. 查询学生成绩");
        System.out.println("0. 退出");
        System.out.print("请输入选择: ");
    }

    /**
     * 主循环
     */
    private void mainLoop() {
        while (true) {
            showMenu();
            int choice = scanner.nextInt();
            scanner.nextLine(); // 消费换行符
            
            switch (choice) {
                case 1:
                    normalNodeJoin();
                    // 新节点加入后不需要重新分发所有数据，只需要让新节点准备好接收数据即可
                    break;
                case 2:
                    nodeVoluntaryLeave();
                    break;
                case 3:
                    nodeCrashFailure();
                    break;
                case 4:
                    showAllNodeStatus();
                    break;
                case 5:
                    queryStudentGrade();
                    break;
                case 0:
                    return;
                default:
                    System.out.println("无效选择，请重新输入");
            }
            
            // 等待一段时间让用户看到结果
            try {
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
    
    /**
     * 正常节点加入
     */
    private void normalNodeJoin() {
        System.out.println("\n=== 正常节点加入 ===");
        
        // 创建新节点
        int newNodeId = nextNodeId++;
        int newPort = nextPort++;
        
        System.out.println("正在创建新节点 " + newNodeId + "，端口: " + newPort);
        
        // 创建新存储节点
        StorageNode newNode = new StorageNode(newNodeId);
        storageNodes.add(newNode);
        client.addStorageNode(newNodeId, newNode);
        
        if (isMasterMode) {
            // Master模式：创建新的工作节点服务
            try {
                MasterMembershipService newService = new MasterMembershipService(
                    "worker-" + newNodeId, false, MASTER_IP, MASTER_PORT, newPort);
                
                Thread newThread = new Thread(() -> {
                    newService.start();
                    startStorageNodeDaemon(newNodeId, newNode);
                });
                
                newThread.start();
                
                // 扩展数组
                MasterMembershipService[] newMasterServices = new MasterMembershipService[masterServices.length + 1];
                Thread[] newServiceThreads = new Thread[serviceThreads.length + 1];
                
                System.arraycopy(masterServices, 0, newMasterServices, 0, masterServices.length);
                System.arraycopy(serviceThreads, 0, newServiceThreads, 0, serviceThreads.length);
                
                newMasterServices[masterServices.length] = newService;
                newServiceThreads[serviceThreads.length] = newThread;
                
                masterServices = newMasterServices;
                serviceThreads = newServiceThreads;
                
                System.out.println("新节点 " + newNodeId + " 已成功加入网络");
                
                // 等待节点稳定
                try {
                    Thread.sleep(2000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                
                // 显示更新后的成员列表
                showNodeStatus();
            } catch (Exception e) {
                System.err.println("创建新节点失败: " + e.getMessage());
            }
        } else {
            // Gossip模式：创建新的Gossip节点服务
            try {
                GossipMembershipService newService = new GossipMembershipService(
                    "gossip-node-" + newNodeId, false, MASTER_IP, MASTER_PORT, newPort);
                
                Thread newThread = new Thread(() -> {
                    newService.start();
                    startStorageNodeDaemon(newNodeId, newNode);
                });
                
                newThread.start();
                
                // 扩展数组
                GossipMembershipService[] newGossipServices = new GossipMembershipService[gossipServices.length + 1];
                Thread[] newServiceThreads = new Thread[serviceThreads.length + 1];
                
                System.arraycopy(gossipServices, 0, newGossipServices, 0, gossipServices.length);
                System.arraycopy(serviceThreads, 0, newServiceThreads, 0, serviceThreads.length);
                
                newGossipServices[gossipServices.length] = newService;
                newServiceThreads[serviceThreads.length] = newThread;
                
                gossipServices = newGossipServices;
                serviceThreads = newServiceThreads;
                
                System.out.println("新节点 " + newNodeId + " 已成功加入网络");
                
                // 等待节点稳定
                try {
                    Thread.sleep(3000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                
                // 显示更新后的成员列表
                showNodeStatus();
            } catch (Exception e) {
                System.err.println("创建新节点失败: " + e.getMessage());
            }
        }
    }
    
    /**
     * 节点主动离开
     */
    private void nodeVoluntaryLeave() {
        System.out.println("\n=== 节点主动离开 ===");
        System.out.print("请输入要离开的节点编号: ");
        int nodeIndex = scanner.nextInt() - 1;
        scanner.nextLine(); // 消费换行符
        
        if (nodeIndex >= 0 && nodeIndex < (isMasterMode ? masterServices.length : gossipServices.length)) {
            System.out.println("节点" + (nodeIndex + 1) + "正在主动离开...");
            
            if (isMasterMode) {
                if (masterServices[nodeIndex] != null) {
                    masterServices[nodeIndex].stop();
                    System.out.println("节点" + (nodeIndex + 1) + "已发送离开通知并停止服务");
                }
            } else {
                if (gossipServices[nodeIndex] != null) {
                    gossipServices[nodeIndex].stop();
                    System.out.println("节点" + (nodeIndex + 1) + "已发送离开通知并停止服务");
                }
            }
            // 等待状态传播完成
            try {
                Thread.sleep(2000); // 等待2秒让状态更新传播完成
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            // 显示更新后的成员列表
            showNodeStatus();
        } else {
            System.out.println("无效的节点编号");
        }
    }

    /**
     * 节点崩溃故障
     */
    private void nodeCrashFailure() {
        System.out.println("\n=== 节点崩溃故障 ===");
        System.out.print("请输入发生故障的节点编号: ");
        int nodeIndex = scanner.nextInt() - 1;
        scanner.nextLine(); // 消费换行符
        
        if (nodeIndex >= 0 && nodeIndex < (isMasterMode ? masterServices.length : gossipServices.length)) {
            System.out.println("模拟节点" + (nodeIndex + 1) + "突然崩溃...");
            
            // 不发送离开通知，直接停止服务模拟崩溃
            if (isMasterMode) {
                if (masterServices[nodeIndex] != null) {
                    masterServices[nodeIndex].stop();
                }
            } else {
                if (gossipServices[nodeIndex] != null) {
                    gossipServices[nodeIndex].stop();
                }
            }
            
            if (nodeIndex < storageNodes.size()) {
                storageNodes.get(nodeIndex).shutdown();
            }
            System.out.println("节点" + (nodeIndex + 1) + "已崩溃");
            
            // 等待状态传播完成
            try {
                Thread.sleep(2000); // 等待2秒让状态更新传播完成
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            
            // 显示更新后的成员列表
            showNodeStatus();
        } else {
            System.out.println("无效的节点编号");
        }
    }
    
    /**
     * 显示所有节点状态
     */
    private void showAllNodeStatus() {
        System.out.println("\n=== 所有节点状态 ===");
        showNodeStatus();
    }
    
    /**
     * 显示节点状态
     */
    private void showNodeStatus() {
        if (isMasterMode) {
            System.out.println("Master模式节点状态:");
            // 显示成员列表
            if (masterServices != null && masterServices.length > 0) {
                System.out.println("当前成员列表:");
                
                // 查找有效的master服务（第一个非空的）
                MembershipList list = null;
                for (MasterMembershipService service : masterServices) {
                    if (service != null) {
                        list = service.getMembershipList();
                        if (list != null) break;
                    }
                }
                
                if (list != null) {
                    System.out.println("MembershipList{localNodeId='" + list.getLocalNodeId() + "', members=[");
                    for (MemberInfo member : list.getAllMembers()) {
                        // 显示所有状态的成员，用不同标记
                        String statusStr;
                        switch (member.getStatus()) {
                            case ALIVE: statusStr = "在线"; break;
                            case SUSPECTED: statusStr = "可疑"; break;
                            case LEFT: statusStr = "已离开"; break;
                            case DEAD: statusStr = "已死亡"; break;
                            default: statusStr = "未知";
                        }
                        System.out.println("  " + member.getNodeId() + " [" + statusStr + "] - IP:" + member.getIp() + 
                                         ", Port:" + member.getPort() + ", Last:" + 
                                         (System.currentTimeMillis() - member.getTimestamp()) + "ms ago");
                    }
                    System.out.println("]}");
                }
            }
            
            // 显示各存储节点上的数据块信息
            for (int i = 0; i < storageNodes.size(); i++) {
                StorageNode node = storageNodes.get(i);
                
                // 检查节点在成员列表中的状态
                String nodeStatus = "离线";
                if (masterServices != null && i < masterServices.length && masterServices[i] != null) {
                    MembershipList list = masterServices[i].getMembershipList();
                    if (list != null) {
                        MemberInfo member = list.getMember("worker-" + node.getNodeId());
                        if (member != null) {
                            switch (member.getStatus()) {
                                case ALIVE: nodeStatus = "在线"; break;
                                case SUSPECTED: nodeStatus = "可疑"; break;
                                case LEFT: nodeStatus = "已离开"; break;
                                case DEAD: nodeStatus = "已死亡"; break;
                                default: nodeStatus = "未知";
                            }
                        }
                    }
                }
                
                System.out.println("存储节点" + node.getNodeId() + " [" + nodeStatus + "]: 存储了数据块 " + node.getStoredBlockIds());
            }
        } else {
            System.out.println("Gossip模式节点状态:");
            if (introducer != null) {
                System.out.println("Introducer节点成员列表:");
                MembershipList list = introducer.getMembershipList();
                if (list != null) {
                    System.out.println("MembershipList{localNodeId='" + list.getLocalNodeId() + "', members=[");
                    for (MemberInfo member : list.getAllMembers()) {
                        // 只显示活跃和怀疑状态的成员
                        if (member.getStatus() == MemberStatus.ALIVE || member.getStatus() == MemberStatus.SUSPECTED) {
                            System.out.println("  " + member.toString());
                        }
                    }
                    System.out.println("]}");
                }
            }
            
            for (int i = 0; i < gossipServices.length; i++) {
                System.out.println("Gossip节点" + (i+1) + "成员列表:");
                if (gossipServices[i] != null) {
                    MembershipList list = gossipServices[i].getMembershipList();
                    if (list != null) {
                        System.out.println("MembershipList{localNodeId='" + list.getLocalNodeId() + "', members=[");
                        for (MemberInfo member : list.getAllMembers()) {
                            // 只显示活跃和怀疑状态的成员
                            if (member.getStatus() == MemberStatus.ALIVE || member.getStatus() == MemberStatus.SUSPECTED) {
                                System.out.println("  " + member.toString());
                            }
                        }
                        System.out.println("]}");
                    }
                }
            }
        }
    }

    /**
     * 查询学生成绩
     */
    private void queryStudentGrade() {
        System.out.println("\n=== 查询学生成绩 ===");
        System.out.print("请输入要查询的学号: ");
        int studentId = scanner.nextInt();
        scanner.nextLine(); // 消费换行符

        client.queryStudentGrade(studentId);
    }
    
    /**
     * 启动存储节点守护进程
     */
    private void startStorageNodeDaemon(int nodeId, StorageNode node) {
        System.out.println("存储节点" + nodeId + "守护进程已启动");
        try {
            while (!Thread.currentThread().isInterrupted()) {
                Thread.sleep(10000); // 每10秒检查一次
            }
        } catch (InterruptedException e) {
            System.out.println("存储节点" + nodeId + "守护进程被中断");
            Thread.currentThread().interrupt();
        }
    }
    
    /**
     * 清理资源
     */
    private void cleanup() {
        System.out.println("\n正在清理资源...");
        
        // 停止所有服务
        if (isMasterMode) {
            if (masterServices != null) {
                for (int i = 0; i < masterServices.length; i++) {
                    if (masterServices[i] != null) {
                        masterServices[i].stop();
                    }
                    if (i < serviceThreads.length && serviceThreads[i] != null) {
                        try {
                            serviceThreads[i].join(1000);
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                        }
                    }
                    if (i < storageNodes.size()) {
                        storageNodes.get(i).shutdown();
                    }
                }
            }
        } else {
            if (gossipServices != null) {
                for (int i = 0; i < gossipServices.length; i++) {
                    if (gossipServices[i] != null) {
                        gossipServices[i].stop();
                    }
                    if (i < serviceThreads.length && serviceThreads[i] != null) {
                        try {
                            serviceThreads[i].join(1000);
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                        }
                    }
                    if (i < storageNodes.size()) {
                        storageNodes.get(i).shutdown();
                    }
                }
            }
            if (introducer != null) {
                introducer.stop();
            }
        }
    }
}