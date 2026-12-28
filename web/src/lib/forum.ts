import type { ForumReply, ForumReport, ForumTopic } from './catalog';
import { gw } from './gateway';

export const FORUM_TABLE_NOT_READY_MESSAGE =
  'Forum database tables are not set up yet. Run the forum SQL script in Supabase to enable posts, replies, likes, and reports.';

export const DEFAULT_FORUM_LOCKED_MESSAGE = 'The forum is locked. Only admins can post.';
export const FORUM_LOCKED_MESSAGE_MAX = 200;

export interface ForumSettings {
  isLocked: boolean;
  lockedMessage: string;
}

export function isForumLockedError(message?: string | null): boolean {
  return Boolean(message && message.toLowerCase().includes('the forum is locked'));
}

function isMissingTableError(status: number, rawText: string): boolean {
  const lower = rawText.toLowerCase();
  return (
    status === 404 ||
    lower.includes('42p01') ||
    lower.includes('pgrst205') ||
    lower.includes('could not find the table') ||
    (lower.includes('relation') && lower.includes('does not exist'))
  );
}

function friendlyForumError(status: number, rawText: string, apiError: string | null, fallback: string): string {
  if (isMissingTableError(status, rawText)) return FORUM_TABLE_NOT_READY_MESSAGE;
  const lower = `${apiError ?? ''} ${rawText}`.toLowerCase();
  if (status === 401) return 'Please sign in to access the Community Forum.';
  if (status === 409 || lower.includes('23505') || lower.includes('duplicate')) {
    return 'You have already performed this action.';
  }
  if (lower.includes('23514') || lower.includes('check constraint')) {
    return 'Please check your message length and category.';
  }
  if (status === 403 || lower.includes('42501') || lower.includes('row-level security') || lower.includes('permission denied')) {
    return apiError ?? 'You do not have permission to perform this action.';
  }
  return apiError ?? fallback;
}

function safeAuthorName(raw: unknown): string {
  const clean = typeof raw === 'string' ? raw.trim() : '';
  if (!clean || clean.includes('@')) return 'Member';
  const digits = clean.replace(/\D/g, '');
  if (/^[+0-9()\s\-]+$/.test(clean) && digits.length >= 7) return 'Member';
  return clean.slice(0, 80);
}

export function formatForumTimestamp(iso: string): string {
  if (!iso) return '';
  const ts = Date.parse(iso);
  if (Number.isNaN(ts)) return iso.slice(0, 10);
  const mins = Math.floor((Date.now() - ts) / 60000);
  if (mins < 1) return 'Just now';
  if (mins < 60) return `${mins}m ago`;
  if (mins < 1440) return `${Math.floor(mins / 60)}h ago`;
  if (mins < 10080) return `${Math.floor(mins / 1440)}d ago`;
  return new Date(ts).toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' });
}

export async function checkIsForumAdmin(userId: string): Promise<boolean> {
  if (!userId.trim()) return false;
  const res = await gw<Array<{ user_id?: string }>>('/rest/v1/forum_admins', {
    method: 'GET',
    query: { select: 'user_id', user_id: `eq.${userId}`, limit: '1' },
  });
  if (res.ok && Array.isArray(res.data)) {
    return res.data.length > 0;
  }
  const rpcRes = await gw<boolean>('/rest/v1/rpc/is_forum_admin', {
    method: 'POST',
    body: {},
  });
  return rpcRes.ok && rpcRes.data === true;
}

export async function fetchForumTopics(currentUserId: string): Promise<{
  ok: boolean;
  topics: ForumTopic[];
  isAdmin: boolean;
  error: string | null;
}> {
  const [postsRes, repliesRes, likesRes, isAdmin] = await Promise.all([
    gw<Array<Record<string, unknown>>>('/rest/v1/forum_posts', {
      method: 'GET',
      query: {
        select: 'id,user_id,author_name,title,category,body,is_pinned,created_at,updated_at',
        order: 'is_pinned.desc,created_at.desc',
        limit: '200',
      },
    }),
    gw<Array<Record<string, unknown>>>('/rest/v1/forum_replies', {
      method: 'GET',
      query: {
        select: 'id,post_id,user_id,author_name,body,created_at,updated_at',
        order: 'created_at.asc',
        limit: '1000',
      },
    }),
    gw<Array<{ post_id?: string; user_id?: string }>>('/rest/v1/forum_likes', {
      method: 'GET',
      query: {
        select: 'post_id,user_id',
        limit: '5000',
      },
    }),
    checkIsForumAdmin(currentUserId),
  ]);

  if (!postsRes.ok) {
    return {
      ok: false,
      topics: [],
      isAdmin,
      error: friendlyForumError(postsRes.status, postsRes.rawText, postsRes.error, 'Could not load forum posts.'),
    };
  }
  if (!repliesRes.ok) {
    return {
      ok: false,
      topics: [],
      isAdmin,
      error: friendlyForumError(repliesRes.status, repliesRes.rawText, repliesRes.error, 'Could not load replies.'),
    };
  }
  if (!likesRes.ok) {
    return {
      ok: false,
      topics: [],
      isAdmin,
      error: friendlyForumError(likesRes.status, likesRes.rawText, likesRes.error, 'Could not load likes.'),
    };
  }

  const repliesByPost = new Map<string, ForumReply[]>();
  for (const r of Array.isArray(repliesRes.data) ? repliesRes.data : []) {
    const id = String(r.id ?? '');
    const postId = String(r.post_id ?? '');
    if (!id || !postId) continue;
    const createdAtIso = String(r.created_at ?? '');
    const updatedAtIso = r.updated_at ? String(r.updated_at) : '';
    const reply: ForumReply = {
      id,
      postId,
      userId: String(r.user_id ?? ''),
      author: safeAuthorName(r.author_name),
      body: String(r.body ?? ''),
      createdAt: formatForumTimestamp(createdAtIso),
      isEdited: Boolean(updatedAtIso && updatedAtIso !== createdAtIso),
    };
    const bucket = repliesByPost.get(postId) ?? [];
    bucket.push(reply);
    repliesByPost.set(postId, bucket);
  }

  const likeCountByPost = new Map<string, number>();
  const likedByMe = new Set<string>();
  for (const l of Array.isArray(likesRes.data) ? likesRes.data : []) {
    const postId = String(l.post_id ?? '');
    const uid = String(l.user_id ?? '');
    if (!postId || !uid) continue;
    likeCountByPost.set(postId, (likeCountByPost.get(postId) ?? 0) + 1);
    if (uid === currentUserId) likedByMe.add(postId);
  }

  const topics: ForumTopic[] = (Array.isArray(postsRes.data) ? postsRes.data : [])
    .map((p): ForumTopic | null => {
      const id = String(p.id ?? '');
      if (!id) return null;
      const createdAtIso = String(p.created_at ?? '');
      const updatedAtIso = p.updated_at ? String(p.updated_at) : '';
      return {
        id,
        userId: String(p.user_id ?? ''),
        title: String(p.title ?? ''),
        category: String(p.category ?? 'General'),
        author: safeAuthorName(p.author_name),
        body: String(p.body ?? ''),
        likes: likeCountByPost.get(id) ?? 0,
        likedByMe: likedByMe.has(id),
        isPinned: Boolean(p.is_pinned),
        createdAt: formatForumTimestamp(createdAtIso),
        isEdited: Boolean(updatedAtIso && updatedAtIso !== createdAtIso),
        replies: repliesByPost.get(id) ?? [],
      };
    })
    .filter((t): t is ForumTopic => t !== null);

  return { ok: true, topics, isAdmin, error: null };
}

export async function createForumPost(
  title: string,
  category: string,
  body: string,
): Promise<{ ok: boolean; error: string | null }> {
  // user_id and author_name are set by the database trigger from auth.uid()
  const res = await gw('/rest/v1/forum_posts', {
    method: 'POST',
    prefer: 'return=representation',
    body: { title: title.trim(), category, body: body.trim() },
  });
  return {
    ok: res.ok,
    error: res.ok ? null : friendlyForumError(res.status, res.rawText, res.error, 'Could not publish post.'),
  };
}

export async function updateForumPost(
  postId: string,
  title: string,
  category: string,
  body: string,
): Promise<{ ok: boolean; error: string | null }> {
  const res = await gw<unknown[]>('/rest/v1/forum_posts', {
    method: 'PATCH',
    query: { id: `eq.${postId}` },
    prefer: 'return=representation',
    body: { title: title.trim(), category, body: body.trim() },
  });
  if (!res.ok) {
    return { ok: false, error: friendlyForumError(res.status, res.rawText, res.error, 'Could not update post.') };
  }
  if (Array.isArray(res.data) && res.data.length === 0) {
    return { ok: false, error: 'You can only edit your own posts.' };
  }
  return { ok: true, error: null };
}

export async function deleteForumPost(postId: string): Promise<{ ok: boolean; error: string | null }> {
  const res = await gw<unknown[]>('/rest/v1/forum_posts', {
    method: 'DELETE',
    query: { id: `eq.${postId}` },
    prefer: 'return=representation',
  });
  if (!res.ok) {
    return { ok: false, error: friendlyForumError(res.status, res.rawText, res.error, 'Could not delete post.') };
  }
  if (Array.isArray(res.data) && res.data.length === 0) {
    return { ok: false, error: 'You do not have permission to delete this post.' };
  }
  return { ok: true, error: null };
}

export async function setForumPostPinned(
  postId: string,
  pinned: boolean,
): Promise<{ ok: boolean; error: string | null }> {
  const res = await gw<unknown[]>('/rest/v1/forum_posts', {
    method: 'PATCH',
    query: { id: `eq.${postId}` },
    prefer: 'return=representation',
    body: { is_pinned: pinned },
  });
  if (!res.ok) {
    return {
      ok: false,
      error: friendlyForumError(res.status, res.rawText, res.error, 'Only an admin can pin or unpin posts.'),
    };
  }
  if (Array.isArray(res.data) && res.data.length === 0) {
    return { ok: false, error: 'Only an admin can pin or unpin posts.' };
  }
  return { ok: true, error: null };
}

export async function createForumReply(
  postId: string,
  body: string,
): Promise<{ ok: boolean; error: string | null }> {
  // user_id and author_name are set by the database trigger from auth.uid()
  const res = await gw('/rest/v1/forum_replies', {
    method: 'POST',
    prefer: 'return=representation',
    body: { post_id: postId, body: body.trim() },
  });
  return {
    ok: res.ok,
    error: res.ok ? null : friendlyForumError(res.status, res.rawText, res.error, 'Could not post reply.'),
  };
}

export async function updateForumReply(
  replyId: string,
  body: string,
): Promise<{ ok: boolean; error: string | null }> {
  const res = await gw<unknown[]>('/rest/v1/forum_replies', {
    method: 'PATCH',
    query: { id: `eq.${replyId}` },
    prefer: 'return=representation',
    body: { body: body.trim() },
  });
  if (!res.ok) {
    return { ok: false, error: friendlyForumError(res.status, res.rawText, res.error, 'Could not update reply.') };
  }
  if (Array.isArray(res.data) && res.data.length === 0) {
    return { ok: false, error: 'You can only edit your own replies.' };
  }
  return { ok: true, error: null };
}

export async function deleteForumReply(replyId: string): Promise<{ ok: boolean; error: string | null }> {
  const res = await gw<unknown[]>('/rest/v1/forum_replies', {
    method: 'DELETE',
    query: { id: `eq.${replyId}` },
    prefer: 'return=representation',
  });
  if (!res.ok) {
    return { ok: false, error: friendlyForumError(res.status, res.rawText, res.error, 'Could not delete reply.') };
  }
  if (Array.isArray(res.data) && res.data.length === 0) {
    return { ok: false, error: 'You do not have permission to delete this reply.' };
  }
  return { ok: true, error: null };
}

export async function setForumLike(
  postId: string,
  userId: string,
  like: boolean,
): Promise<{ ok: boolean; error: string | null }> {
  if (like) {
    const res = await gw('/rest/v1/forum_likes', {
      method: 'POST',
      prefer: 'return=minimal',
      body: { post_id: postId },
    });
    if (res.ok || res.status === 409 || res.rawText.includes('23505')) {
      return { ok: true, error: null };
    }
    return { ok: false, error: friendlyForumError(res.status, res.rawText, res.error, 'Could not like post.') };
  }
  const res = await gw('/rest/v1/forum_likes', {
    method: 'DELETE',
    query: { post_id: `eq.${postId}`, user_id: `eq.${userId}` },
  });
  return {
    ok: res.ok,
    error: res.ok ? null : friendlyForumError(res.status, res.rawText, res.error, 'Could not remove like.'),
  };
}

export async function submitForumReport(
  targetType: 'post' | 'reply',
  postId: string,
  replyId: string | null,
  reason: string,
): Promise<{ ok: boolean; error: string | null }> {
  const payload: Record<string, string> = {
    target_type: targetType,
    post_id: postId,
    reason: reason.trim(),
  };
  if (targetType === 'reply' && replyId) payload.reply_id = replyId;
  const res = await gw('/rest/v1/forum_reports', {
    method: 'POST',
    prefer: 'return=minimal',
    body: payload,
  });
  if (!res.ok) {
    if (res.status === 409 || res.rawText.includes('23505')) {
      return { ok: false, error: 'You already reported this item.' };
    }
    return { ok: false, error: friendlyForumError(res.status, res.rawText, res.error, 'Could not submit report.') };
  }
  return { ok: true, error: null };
}

export async function fetchForumReports(): Promise<{
  ok: boolean;
  reports: ForumReport[];
  error: string | null;
}> {
  const res = await gw<Array<Record<string, unknown>>>('/rest/v1/forum_reports', {
    method: 'GET',
    query: {
      select: 'id,target_type,post_id,reply_id,reason,status,created_at',
      order: 'created_at.desc',
      limit: '200',
    },
  });
  if (!res.ok) {
    return {
      ok: false,
      reports: [],
      error: friendlyForumError(res.status, res.rawText, res.error, 'Could not load reports.'),
    };
  }
  const reports: ForumReport[] = (Array.isArray(res.data) ? res.data : [])
    .map((r): ForumReport | null => {
      const id = String(r.id ?? '');
      if (!id) return null;
      return {
        id,
        targetType: r.target_type === 'reply' ? 'reply' : 'post',
        postId: String(r.post_id ?? ''),
        replyId: r.reply_id ? String(r.reply_id) : null,
        reason: String(r.reason ?? ''),
        status:
          r.status === 'reviewed' || r.status === 'dismissed' ? r.status : 'open',
        createdAt: formatForumTimestamp(String(r.created_at ?? '')),
      };
    })
    .filter((r): r is ForumReport => r !== null);
  return { ok: true, reports, error: null };
}

export async function updateForumReportStatus(
  reportId: string,
  status: 'open' | 'reviewed' | 'dismissed',
): Promise<{ ok: boolean; error: string | null }> {
  const res = await gw<unknown[]>('/rest/v1/forum_reports', {
    method: 'PATCH',
    query: { id: `eq.${reportId}` },
    prefer: 'return=representation',
    body: { status },
  });
  if (!res.ok) {
    return {
      ok: false,
      error: friendlyForumError(res.status, res.rawText, res.error, 'Could not update report status.'),
    };
  }
  if (Array.isArray(res.data) && res.data.length === 0) {
    return { ok: false, error: 'Only an admin can update report status.' };
  }
  return { ok: true, error: null };
}

export async function fetchForumSettings(): Promise<{
  ok: boolean;
  settings: ForumSettings;
  error: string | null;
}> {
  const res = await gw<Array<{ is_locked?: boolean; locked_message?: string | null }>>('/rest/v1/forum_settings', {
    method: 'GET',
    query: {
      id: 'eq.true',
      select: 'is_locked,locked_message',
    },
  });
  if (!res.ok) {
    return {
      ok: false,
      settings: { isLocked: false, lockedMessage: '' },
      error: friendlyForumError(res.status, res.rawText, res.error, 'Could not load forum lock status.'),
    };
  }
  const row = Array.isArray(res.data) ? res.data[0] : undefined;
  const isLocked = Boolean(row?.is_locked);
  const lockedMessage = typeof row?.locked_message === 'string'
    ? row.locked_message.trim().slice(0, FORUM_LOCKED_MESSAGE_MAX)
    : '';
  return { ok: true, settings: { isLocked, lockedMessage }, error: null };
}

export async function updateForumSettings(
  isLocked: boolean,
  lockedMessage: string,
): Promise<{ ok: boolean; settings: ForumSettings | null; error: string | null }> {
  const cleanMessage = isLocked ? lockedMessage.trim().slice(0, FORUM_LOCKED_MESSAGE_MAX) : '';
  const payload = {
    is_locked: Boolean(isLocked),
    locked_message: cleanMessage ? cleanMessage : null,
  };
  const res = await gw<Array<{ is_locked?: boolean; locked_message?: string | null }>>('/rest/v1/forum_settings', {
    method: 'PATCH',
    query: { id: 'eq.true' },
    prefer: 'return=representation',
    body: payload,
  });
  if (!res.ok) {
    return {
      ok: false,
      settings: null,
      error: friendlyForumError(res.status, res.rawText, res.error, 'Only an admin can change the forum lock.'),
    };
  }
  if (Array.isArray(res.data) && res.data.length === 0) {
    return { ok: false, settings: null, error: 'Only an admin can change the forum lock.' };
  }
  const row = Array.isArray(res.data) ? res.data[0] : undefined;
  const nextLocked = typeof row?.is_locked === 'boolean' ? row.is_locked : Boolean(isLocked);
  const nextMessage = typeof row?.locked_message === 'string'
    ? row.locked_message.trim().slice(0, FORUM_LOCKED_MESSAGE_MAX)
    : '';
  return { ok: true, settings: { isLocked: nextLocked, lockedMessage: nextMessage }, error: null };
}
