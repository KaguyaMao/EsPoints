package com.example.espoints.capturepoint;

import com.example.espoints.util.EspetroTeamBridge;
import com.example.espoints.util.ModLogger;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.*;

/**
 * 据点类 - 表示一个据点区域及其状态
 * 实现了可序列化接口，用于网络传输和持久化存储
 */
public class CapturePoint {
    // 据点基本信息
    private final String name;           // 据点名称
    private final BlockPos pos1;         // 第一个坐标点
    private final BlockPos pos2;         // 第二个坐标点
    private final int batch;             // 据点所属批次
    
    // 据点状态信息
    private CaptureState state;          // 当前核心状态
    private DisplayState displayState;   // 当前显示状态
    private String captorName;           // 占领者名称
    private int progress;                // 占领进度 (0-100)
    private double preciseProgress;      // 按 elapsed tick 积分，避免短检查间隔加速
    private int progressArrows;
    // Server-side history survives lowering a flag and resets with the round's point instance.
    private String lastRaasOwner;

    int recordRaasCapture(String team, RaasCaptureRewards rewards) {
        if (team.equals(lastRaasOwner)) return 0;
        int tickets = lastRaasOwner == null ? rewards.neutral() : rewards.enemy();
        lastRaasOwner = team;
        return tickets;
    }
    private String flagImage = "";
    private ObjectiveMarker objectiveMarker = ObjectiveMarker.NONE;
    private long capturedStateStartTime; // 已占领状态开始时间（用于进度恢复）
    
    // 边界坐标（预计算以提高性能）
    private final int minX, minY, minZ;
    private final int maxX, maxY, maxZ;
    
    /**
     * 构造函数 - 创建一个新的据点
     * @param name 据点名称
     * @param pos1 第一个坐标点
     * @param pos2 第二个坐标点
     */
    public CapturePoint(String name, BlockPos pos1, BlockPos pos2) {
        this(name, pos1, pos2, 1); // 默认批次为1
    }
    
    /**
     * 构造函数 - 创建一个新的据点，带批次信息
     * @param name 据点名称
     * @param pos1 第一个坐标点
     * @param pos2 第二个坐标点
     * @param batch 据点所属批次
     */
    public CapturePoint(String name, BlockPos pos1, BlockPos pos2, int batch) {
        this.name = name;
        this.pos1 = pos1;
        this.pos2 = pos2;
        this.batch = batch;
        
        // 计算边界坐标
        this.minX = Math.min(pos1.getX(), pos2.getX());
        this.maxX = Math.max(pos1.getX(), pos2.getX());
        this.minY = Math.min(pos1.getY(), pos2.getY());
        this.maxY = Math.max(pos1.getY(), pos2.getY());
        this.minZ = Math.min(pos1.getZ(), pos2.getZ());
        this.maxZ = Math.max(pos1.getZ(), pos2.getZ());
        
        // 初始化状态
        this.state = CaptureState.NEUTRAL;
        this.displayState = DisplayState.NEUTRAL;
        this.captorName = "";
        this.progress = 0;
        this.preciseProgress = 0.0D;
        this.capturedStateStartTime = 0;
        
        ModLogger.debug("创建据点: " + name + " (批次 " + batch + ") 从 (" + pos1.getX() + "," + pos1.getY() + "," + pos1.getZ() + ") 到 (" + pos2.getX() + "," + pos2.getY() + "," + pos2.getZ() + ")");
        
    }
    
    /**
     * 检查指定位置是否在据点范围内
     * @param pos 要检查的位置
     * @return 如果位置在据点范围内则返回true，否则返回false
     */
    public boolean isPositionInside(BlockPos pos) {
        int x = pos.getX();
        int y = pos.getY();
        int z = pos.getZ();
        
        return x >= minX && x <= maxX &&
               y >= minY && y <= maxY &&
               z >= minZ && z <= maxZ;
    }
    
    /**
     * 更新据点状态
     * @param playersInPoint 在据点内的玩家列表
     */
    public void updateStatus(List<? extends Player> playersInPoint) {
        updateStatus(playersInPoint, 40);
    }

    /**
     * Updates the state by real elapsed game ticks. Forty ticks preserves the
     * historical five-point step; any configured sampling interval therefore
     * has the same wall-clock capture duration.
     */
    public void updateStatus(List<? extends Player> playersInPoint, int elapsedTicks) {
        updateFromCounts(getTeamGroups(playersInPoint), elapsedTicks);
    }

    void updateFromCounts(Map<String, Integer> teamGroups, int elapsedTicks) {
        if (elapsedTicks < 0) {
            throw new IllegalArgumentException("elapsedTicks must not be negative");
        }
        progressArrows = 0;
        try {
            
            switch (state) {
                case NEUTRAL:
                case CAPTURING_FLAG:
                case CAPTURING_CONTESTED:
                    handleNeutralState(teamGroups, elapsedTicks);
                    break;
                case CONTESTED:
                    handleContestedState(teamGroups, elapsedTicks);
                    break;
                case CAPTURING_DOWN:
                    handleCapturingDownState(teamGroups, elapsedTicks);
                    break;
                case CAPTURED:
                    handleCapturedState(teamGroups, elapsedTicks);
                    break;
            }
            
            // 更新显示状态
            updateDisplayState();
            
            ModLogger.debug("据点 " + name + " 更新后状态: " + state + ", 显示状态: " + getDisplayState() + ", 进度: " + progress + ", 占领者: " + captorName);
        } catch (Exception e) {
            ModLogger.error("更新据点状态时发生异常: " + e.getMessage());
        }
    }
    
    /**
     * 处理中立状态
     */
    private void handleNeutralState(Map<String, Integer> teamGroups, int elapsedTicks) {
        if (teamGroups.isEmpty()) {
            resetToNeutral("据点 " + name + " 保持中立状态，无阵营玩家在点内");
            return;
        }

        pushNeutralProgressByMajority(teamGroups, elapsedTicks);
    }
    
    /**
     * 处理争夺状态
     */
    private void handleContestedState(Map<String, Integer> teamGroups,
                                      int elapsedTicks) {
        if (teamGroups.isEmpty()) {
            // 玩家全部离开，回到已占领状态
            state = CaptureState.CAPTURED;
            capturedStateStartTime = 0; // 重置已占领状态开始时间
            ModLogger.debug("据点 " + name + " 玩家离开，回到已占领状态");
            return;
        }

        pushCapturedProgressByMajority(teamGroups, elapsedTicks);
    }
    
    /**
     * 处理降旗状态
     */
    private void handleCapturingDownState(Map<String, Integer> teamGroups,
                                          int elapsedTicks) {
        if (teamGroups.isEmpty()) {
            // 玩家全部离开，根据当前进度决定状态
            if (preciseProgress <= 0.0D) {
                resetToNeutral("据点 " + name + " 玩家离开，进度已耗尽，回到中立状态");
            } else {
                // 进度还很高，回到已占领状态
                state = CaptureState.CAPTURED;
                capturedStateStartTime = 0; // 重置已占领状态开始时间
                ModLogger.debug("据点 " + name + " 玩家离开，进度仍高，回到已占领状态");
            }
            return;
        }

        pushCapturedProgressByMajority(teamGroups, elapsedTicks);
    }
    
    /**
     * 处理已占领状态
     */
    private void handleCapturedState(Map<String, Integer> teamGroups,
                                     int elapsedTicks) {
        if (!teamGroups.isEmpty()) {
            capturedStateStartTime = 0;
            pushCapturedProgressByMajority(teamGroups, elapsedTicks);
            return;
        }
        // 记录已占领状态开始时间
        if (capturedStateStartTime == 0) {
            capturedStateStartTime = System.currentTimeMillis();
        }
        
        
        // 检查进度是否未满，如果未满且已占领状态持续5秒以上，将进度设置为满
        if (state == CaptureState.CAPTURED && progress < 100) {
            long currentTime = System.currentTimeMillis();
            long duration = currentTime - capturedStateStartTime;
            if (duration >= 5000) { // 5秒
                setPreciseProgress(100.0D);
                ModLogger.debug("据点 " + name + " 已占领状态持续5秒，进度自动恢复到100%");
            }
        }
    }

    private void pushNeutralProgressByMajority(Map<String, Integer> teamGroups,
                                               int elapsedTicks) {
        int advantage = attackAdvantage(teamGroups);
        if (advantage == 0) {
            state = CaptureState.CAPTURING_CONTESTED;
            ModLogger.debug("据点 " + name + " 双方人数相同，升旗进度暂停，队伍数量: " + teamGroups.size());
            return;
        }

        String majorityTeam = advantage > 0 ? EspetroTeamBridge.ATTACK : EspetroTeamBridge.DEFEND;
        int rate = CaptureProgressIntegrator.multiplier(Math.abs(advantage));
        if (captorName == null || captorName.isEmpty()) {
            captorName = majorityTeam;
        }

        if (EspetroTeamBridge.isSameTeam(majorityTeam, captorName)) {
            changeProgress(rate, elapsedTicks);
            if (preciseProgress >= 100.0D) {
                captureForTeam(majorityTeam);
            } else {
                state = CaptureState.CAPTURING_FLAG;
                ModLogger.debug("据点 " + name + " 多数方 " + majorityTeam + " 推进升旗，进度: " + progress + "，人数: " + teamGroups.get(majorityTeam));
            }
            return;
        }

        changeProgress(-rate, elapsedTicks);
        if (preciseProgress <= 0.0D) {
            captorName = majorityTeam;
            state = CaptureState.CAPTURING_FLAG;
            ModLogger.debug("据点 " + name + " 原升旗进度被压制清空，多数方切换为 " + majorityTeam);
        } else {
            state = CaptureState.CAPTURING_CONTESTED;
            ModLogger.debug("据点 " + name + " 多数方 " + majorityTeam + " 正在压制 " + captorName + " 的升旗进度，进度: " + progress);
        }
    }

    private void pushCapturedProgressByMajority(Map<String, Integer> teamGroups,
                                                int elapsedTicks) {
        if (captorName == null || captorName.isEmpty()) {
            pushNeutralProgressByMajority(teamGroups, elapsedTicks);
            return;
        }

        int advantage = attackAdvantage(teamGroups);
        if (advantage == 0) {
            state = CaptureState.CONTESTED;
            capturedStateStartTime = 0;
            ModLogger.debug("据点 " + name + " 双方人数相同，降旗/恢复进度暂停，队伍数量: " + teamGroups.size());
            return;
        }

        String majorityTeam = advantage > 0 ? EspetroTeamBridge.ATTACK : EspetroTeamBridge.DEFEND;
        int rate = CaptureProgressIntegrator.multiplier(Math.abs(advantage));
        if (EspetroTeamBridge.isSameTeam(majorityTeam, captorName)) {
            changeProgress(rate, elapsedTicks);
            state = CaptureState.CAPTURED;
            if (preciseProgress >= 100.0D) {
                capturedStateStartTime = 0;
            }
            ModLogger.debug("据点 " + name + " 占领方 " + captorName + " 人数占优，恢复进度: " + progress);
            return;
        }

        changeProgress(-rate, elapsedTicks);
        capturedStateStartTime = 0;
        if (preciseProgress <= 0.0D) {
            resetToNeutral("据点 " + name + " 被多数方 " + majorityTeam + " 降旗完成，回到中立状态");
        } else {
            state = CaptureState.CAPTURING_DOWN;
            ModLogger.debug("据点 " + name + " 多数方 " + majorityTeam + " 正在降旗，进度: " + progress + "，占领方: " + captorName);
        }
    }

    private static int attackAdvantage(Map<String, Integer> teamGroups) {
        return teamGroups.getOrDefault(EspetroTeamBridge.ATTACK, 0)
            - teamGroups.getOrDefault(EspetroTeamBridge.DEFEND, 0);
    }

    private void captureForTeam(String teamName) {
        captorName = teamName;
        setPreciseProgress(100.0D);
        state = CaptureState.CAPTURED;
        capturedStateStartTime = 0;
        ModLogger.info("据点 " + name + " 被占领，占领者: " + captorName);
    }

    private void resetToNeutral(String reason) {
        state = CaptureState.NEUTRAL;
        setPreciseProgress(0.0D);
        captorName = "";
        capturedStateStartTime = 0;
        ModLogger.debug(reason);
    }

    private void changeProgress(int signedRate, int elapsedTicks) {
        double previous = preciseProgress;
        setPreciseProgress(CaptureProgressIntegrator.advance(
            preciseProgress, signedRate, elapsedTicks));
        progressArrows = preciseProgress == previous ? 0 : signedRate;
    }

    private void setPreciseProgress(double value) {
        preciseProgress = CaptureProgressIntegrator.clamp(value);
        progress = CaptureProgressIntegrator.display(preciseProgress);
    }
    
    /**
     * 更新显示状态
     */
    private void updateDisplayState() {
        switch (state) {
            case NEUTRAL:
                displayState = DisplayState.NEUTRAL;
                // 确保中立状态下显示状态正确
                captorName = "";
                break;
            case CAPTURING_FLAG:
                displayState = DisplayState.CAPTURING_FLAG_SINGLE;
                break;
            case CONTESTED:
                displayState = DisplayState.CONTESTED_MULTI;
                break;
            case CAPTURING_CONTESTED:
                displayState = DisplayState.CAPTURING_CONTESTED_MULTI;
                break;
            case CAPTURING_DOWN:
                displayState = DisplayState.CAPTURING_DOWN;
                break;
            case CAPTURED:
                displayState = DisplayState.CAPTURED;
                break;
        }
    }
    
    /**
     * 根据队伍分组玩家
     * @param playersInPoint 玩家列表
     * @return 按照队伍分组的玩家映射
     */
    private Map<String, Integer> getTeamGroups(List<? extends Player> playersInPoint) {
        Map<String, Integer> teamGroups = new HashMap<>();
        
        for (Player player : playersInPoint) {
            if (!(player instanceof ServerPlayer serverPlayer)) {
                continue;
            }
            String teamName = EspetroTeamBridge.getServerPlayerTeam(serverPlayer);
            if (teamName == null) {
                continue;
            }
            
            teamGroups.merge(teamName, 1, Integer::sum);
        }
        
        return teamGroups;
    }
    
    // Getter和Setter方法
    public String getName() { return name; }
    public BlockPos getPos1() { return pos1; }
    public BlockPos getPos2() { return pos2; }
    public CaptureState getState() { return state; }
    public void setState(CaptureState state) { this.state = state; }
    public DisplayState getDisplayState() { return displayState; }
    public void setDisplayState(DisplayState displayState) { this.displayState = displayState; }
    public String getCaptorName() { return captorName; }
    public void setCaptorName(String captorName) {
        String canonicalTeam = EspetroTeamBridge.canonicalizeTeamName(captorName);
        this.captorName = canonicalTeam != null ? canonicalTeam : captorName;
    }
    public int getProgress() { return progress; }
    public void setProgress(int progress) { setPreciseProgress(progress); }
    public String getOwnerTeam() { return ownerTeam(state, captorName); }
    public int getProgressArrows() { return progressArrows; }
    public String getFlagImage() { return flagImage; }
    public ObjectiveMarker getObjectiveMarker() { return objectiveMarker; }

    public enum ObjectiveMarker { NONE, ATTACK, DEFEND, LOCKED, ACTIVE_UNMARKED }

    private static String ownerTeam(CaptureState state, String captor) {
        return switch (state) {
            case CAPTURED, CAPTURING_DOWN, CONTESTED -> captor;
            default -> "";
        };
    }
    
    /**
     * 获取据点信息字符串
     * @return 据点信息字符串
     */
    public String getInfoString() {
        return name + " (批次 " + batch + ") - " + state + " - " + progress + "% - 占领者: " + captorName;
    }
    
    /**
     * 获取据点所属批次
     * @return 据点所属批次
     */
    public int getBatch() {
        return batch;
    }
    
    /**
     * 可序列化的据点数据类
     * 用于在网络间传输据点数据
     */
    public static class SerializableCapturePoint {
        public final String name;
        public final BlockPos pos1;
        public final BlockPos pos2;
        public final int batch;
        public final CaptureState state;
        public final DisplayState displayState;
        public final String captorName;
        public final int progress;
        public final int progressArrows;
        public final String flagImage;
        public final ObjectiveMarker objectiveMarker;
        
        public SerializableCapturePoint(String name, BlockPos pos1, BlockPos pos2, int batch,
                                      CaptureState state, DisplayState displayState, 
                                      String captorName, int progress) {
            this(name, pos1, pos2, batch, state, displayState, captorName, progress,
                0, "", ObjectiveMarker.NONE);
        }

        private SerializableCapturePoint(String name, BlockPos pos1, BlockPos pos2, int batch,
                                         CaptureState state, DisplayState displayState, String captorName,
                                         int progress, int progressArrows, String flagImage,
                                         ObjectiveMarker objectiveMarker) {
            this.name = name;
            this.pos1 = pos1;
            this.pos2 = pos2;
            this.batch = batch;
            this.state = state;
            this.displayState = displayState;
            this.captorName = captorName;
            this.progress = progress;
            this.progressArrows = progressArrows;
            this.flagImage = flagImage;
            this.objectiveMarker = objectiveMarker;
        }

        public String ownerTeam() {
            return CapturePoint.ownerTeam(state, captorName);
        }

        public SerializableCapturePoint withMapPresentation(String flag, ObjectiveMarker marker) {
            return new SerializableCapturePoint(name, pos1, pos2, batch, state, displayState, captorName,
                progress, marker == ObjectiveMarker.LOCKED ? 0 : progressArrows, flag, marker);
        }
        
        /**
         * 从网络数据包读取据点信息
         * @param buf 网络数据包缓冲区
         * @return 可序列化的据点对象
         */
        public static SerializableCapturePoint fromNetwork(FriendlyByteBuf buf) {
            try {
                String name = buf.readUtf(32);
                BlockPos pos1 = buf.readBlockPos();
                BlockPos pos2 = buf.readBlockPos();
                int batch = buf.readVarInt();
                int stateId = buf.readUnsignedByte();
                int displayStateId = buf.readUnsignedByte();
                CaptureState[] states = CaptureState.values();
                DisplayState[] displayStates = DisplayState.values();
                if (stateId >= states.length || displayStateId >= displayStates.length) {
                    throw new IllegalArgumentException("未知的据点状态编号");
                }
                CaptureState state = states[stateId];
                DisplayState displayState = displayStates[displayStateId];
                String captorName = buf.readUtf(32);
                int progress = buf.readVarInt();
                validateNetworkFields(name, pos1, pos2, batch, captorName, progress);
                int arrows = buf.readByte();
                if (Math.abs(arrows) > 4) {
                    throw new IllegalArgumentException("Invalid capture progress arrows");
                }
                String flagImage = buf.readUtf(96);
                ObjectiveMarker marker = buf.readEnum(ObjectiveMarker.class);
                return new SerializableCapturePoint(name, pos1, pos2, batch, state, displayState,
                    captorName, progress, arrows, flagImage, marker);
            } catch (Exception e) {
                ModLogger.error("从网络数据包读取据点信息时发生异常: " + e.getMessage());
                throw new IllegalArgumentException("无法解码据点信息", e);
            }
        }
        
        /**
         * 将据点信息写入网络数据包
         * @param buf 网络数据包缓冲区
         */
        public void toNetwork(FriendlyByteBuf buf) {
            validateNetworkFields(name, pos1, pos2, batch, captorName, progress);
            if (state == null || displayState == null) {
                throw new IllegalArgumentException("据点状态不能为空");
            }
            buf.writeUtf(name, 32);
            buf.writeBlockPos(pos1);
            buf.writeBlockPos(pos2);
            buf.writeVarInt(batch);
            buf.writeByte(state.ordinal());
            buf.writeByte(displayState.ordinal());
            buf.writeUtf(captorName, 32);
            buf.writeVarInt(progress);
            buf.writeByte(progressArrows);
            buf.writeUtf(flagImage, 96);
            buf.writeEnum(objectiveMarker);
        }

        private static void validateNetworkFields(
                String name, BlockPos pos1, BlockPos pos2, int batch,
                String captorName, int progress) {
            if (name == null || name.isBlank() || name.length() > 32
                || captorName == null || captorName.length() > 32
                || pos1 == null || pos2 == null
                || batch < 1 || batch > 64
                || progress < 0 || progress > 100) {
                throw new IllegalArgumentException("据点网络字段超出协议限制");
            }
        }
    }
    
    /**
     * 将据点转换为可序列化的对象
     * @return 可序列化的据点对象
     */
    public SerializableCapturePoint toSerializable() {
        return new SerializableCapturePoint(
            name, pos1, pos2, batch, state, displayState, captorName, progress,
            progressArrows, flagImage, objectiveMarker
        );
    }
    
    /**
     * 从可序列化的对象恢复据点状态
     * @param serializable 可序列化的据点对象
     */
    public void restoreFromSerializable(SerializableCapturePoint serializable) {
        // 注意：name, pos1, pos2 是不可变的，不需要恢复
        this.state = serializable.state;
        this.displayState = serializable.displayState;
        this.captorName = serializable.captorName;
        this.progressArrows = serializable.progressArrows;
        this.flagImage = serializable.flagImage;
        this.objectiveMarker = serializable.objectiveMarker;
        setPreciseProgress(serializable.progress);
    }
}
