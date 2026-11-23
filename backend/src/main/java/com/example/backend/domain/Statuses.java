package com.example.backend.domain;

/**
 * 数据库状态码及业务状态的集中定义。
 */
public final class Statuses {

    private Statuses() {
    }

    /**
     * 用户账号状态。
     */
    public enum UserStatus {
        NORMAL(1),
        DISABLED(2),
        CANCELLED(3);

        private final int code;

        UserStatus(int code) {
            this.code = code;
        }

        /**
         * 获取数据库状态码。
         *
         * @return 状态码
         */
        public int code() {
            return code;
        }
    }

    /**
     * 需求状态。
     */
    public enum DemandStatus {
        DRAFT(0),
        OPEN(1),
        IN_PROGRESS(2),
        COMPLETED(3),
        CANCELLED(4),
        EXPIRED(5);

        private final int code;

        DemandStatus(int code) {
            this.code = code;
        }

        /**
         * 获取数据库状态码。
         *
         * @return 状态码
         */
        public int code() {
            return code;
        }
    }

    /**
     * 接单状态。
     */
    public enum AcceptanceStatus {
        PENDING(0),
        IN_PROGRESS(1),
        COMPLETED(2),
        CANCELLED(3),
        EXPIRED(4);

        private final int code;

        AcceptanceStatus(int code) {
            this.code = code;
        }

        /**
         * 获取数据库状态码。
         *
         * @return 状态码
         */
        public int code() {
            return code;
        }
    }

    /**
     * 会话类型。
     */
    public enum ConversationType {
        GROUP(1),
        PRIVATE(2);

        private final int code;

        ConversationType(int code) {
            this.code = code;
        }

        /**
         * 获取数据库状态码。
         *
         * @return 状态码
         */
        public int code() {
            return code;
        }
    }

    /**
     * 会话状态。
     */
    public enum ConversationStatus {
        ACTIVE(1),
        COMPLETED(2),
        ARCHIVED(3);

        private final int code;

        ConversationStatus(int code) {
            this.code = code;
        }

        /**
         * 获取数据库状态码。
         *
         * @return 状态码
         */
        public int code() {
            return code;
        }
    }

    /**
     * 消息类型。
     */
    public enum MessageType {
        TEXT(1),
        IMAGE(2);

        private final int code;

        MessageType(int code) {
            this.code = code;
        }

        /**
         * 获取数据库状态码。
         *
         * @return 状态码
         */
        public int code() {
            return code;
        }
    }

    /**
     * 消息状态。
     */
    public enum MessageStatus {
        NORMAL(1),
        WITHDRAWN(2);

        private final int code;

        MessageStatus(int code) {
            this.code = code;
        }

        /**
         * 获取数据库状态码。
         *
         * @return 状态码
         */
        public int code() {
            return code;
        }
    }

    /**
     * 会话成员角色。
     */
    public enum MemberRole {
        PUBLISHER(1),
        ACCEPTOR(2);

        private final int code;

        MemberRole(int code) {
            this.code = code;
        }

        /**
         * 获取数据库状态码。
         *
         * @return 状态码
         */
        public int code() {
            return code;
        }
    }

    /**
     * 会话成员状态。
     */
    public enum MemberStatus {
        ACTIVE(1),
        LEFT(2);

        private final int code;

        MemberStatus(int code) {
            this.code = code;
        }

        /**
         * 获取数据库状态码。
         *
         * @return 状态码
         */
        public int code() {
            return code;
        }
    }
}
