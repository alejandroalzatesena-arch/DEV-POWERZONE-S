export interface InternalMessage {
  id: number;
  senderId: number;
  senderName: string;
  audienceType: string;
  targetRole: string | null;
  title: string;
  body: string;
  attachmentUrl: string | null;
  link: string | null;
  templateCode: string | null;
  sentAt: string;
  recipientCount: number;
  readCount: number;
  ackCount: number;
  readByMe: boolean;
  ackByMe: boolean;
}

export interface MessageInbox {
  items: InternalMessage[];
  unread: number;
}

export interface MessageRecipient {
  messageId: number;
  userId: number;
  userName: string;
  readAt: string | null;
  ackAt: string | null;
  deliveredAt: string | null;
}

export interface SendMessageRequest {
  audienceType: 'INDIVIDUAL' | 'ROLE' | 'GROUP' | 'ALL';
  targetRole?: string;
  userIds?: number[];
  title: string;
  body: string;
  attachmentUrl?: string;
  link?: string;
  templateCode?: string;
  sendNotification?: boolean;
}
