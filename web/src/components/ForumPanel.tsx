import React, { useCallback, useEffect, useState } from 'react';
import {
  Flag,
  Heart,
  MessageSquare,
  Pencil,
  Pin,
  RefreshCw,
  Send,
  Trash2,
  X,
} from 'lucide-react';
import { FORUM_LIMITS, type ForumReply, type ForumReport, type ForumTopic } from '../lib/catalog';
import {
  createForumPost,
  createForumReply,
  deleteForumPost,
  deleteForumReply,
  fetchForumReports,
  fetchForumTopics,
  setForumLike,
  setForumPostPinned,
  submitForumReport,
  updateForumPost,
  updateForumReply,
  updateForumReportStatus,
} from '../lib/forum';

const CATEGORIES = ['All', 'Announcements', 'Integrations', 'Troubleshooting', 'General'] as const;
const REPORT_PRESETS = ['Spam or scam', 'Abusive content', 'Misleading info', 'Off-topic'];

export const ForumPanel: React.FC<{
  currentUserId: string;
  onToast: (msg: string) => void;
}> = ({ currentUserId, onToast }) => {
  const [topics, setTopics] = useState<ForumTopic[]>([]);
  const [isAdmin, setIsAdmin] = useState(false);
  const [isLoading, setIsLoading] = useState(true);
  const [isBusy, setIsBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [cat, setCat] = useState<string>('All');

  // Create form
  const [title, setTitle] = useState('');
  const [postCategory, setPostCategory] = useState('Integrations');
  const [body, setBody] = useState('');

  // Reply drafts
  const [replyDrafts, setReplyDrafts] = useState<Record<string, string>>({});

  // Edit post modal
  const [editingPost, setEditingPost] = useState<ForumTopic | null>(null);
  const [editTitle, setEditTitle] = useState('');
  const [editCategory, setEditCategory] = useState('Integrations');
  const [editBody, setEditBody] = useState('');

  // Edit reply modal
  const [editingReply, setEditingReply] = useState<ForumReply | null>(null);
  const [editReplyBody, setEditReplyBody] = useState('');

  // Confirm delete modal
  const [confirmDelete, setConfirmDelete] = useState<
    { type: 'post'; id: string; label: string } | { type: 'reply'; id: string; label: string } | null
  >(null);

  // Report modal
  const [reportTarget, setReportTarget] = useState<{
    targetType: 'post' | 'reply';
    postId: string;
    replyId: string | null;
    label: string;
  } | null>(null);
  const [reportReason, setReportReason] = useState('');

  // Admin reports modal
  const [reportsOpen, setReportsOpen] = useState(false);
  const [reports, setReports] = useState<ForumReport[]>([]);
  const [reportsLoading, setReportsLoading] = useState(false);
  const [reportsError, setReportsError] = useState<string | null>(null);

  const loadForum = useCallback(async () => {
    if (!currentUserId.trim()) {
      setTopics([]);
      setIsAdmin(false);
      setIsLoading(false);
      setError('Please sign in to access the Community Forum.');
      return;
    }
    setIsLoading(true);
    setError(null);
    const res = await fetchForumTopics(currentUserId);
    setIsLoading(false);
    setIsAdmin(res.isAdmin);
    if (!res.ok) {
      setError(res.error ?? 'Could not load forum posts.');
      return;
    }
    setTopics(res.topics);
  }, [currentUserId]);

  const loadReports = useCallback(async () => {
    setReportsLoading(true);
    setReportsError(null);
    const res = await fetchForumReports();
    setReportsLoading(false);
    if (!res.ok) {
      setReportsError(res.error ?? 'Could not load reports.');
      return;
    }
    setReports(res.reports);
  }, []);

  useEffect(() => {
    void loadForum();
  }, [loadForum]);

  useEffect(() => {
    if (isAdmin) {
      void loadReports();
    }
  }, [isAdmin, loadReports]);

  const allowedPostCategories = isAdmin
    ? ['Announcements', 'Integrations', 'Troubleshooting', 'General']
    : ['Integrations', 'Troubleshooting', 'General'];

  const visible = cat === 'All' ? topics : topics.filter((t) => t.category === cat);
  const openReportsCount = reports.filter((r) => r.status === 'open').length;

  const handleCreatePost = async (e: React.FormEvent) => {
    e.preventDefault();
    const cleanTitle = title.trim();
    const cleanBody = body.trim();
    if (cleanTitle.length < FORUM_LIMITS.titleMin || cleanTitle.length > FORUM_LIMITS.titleMax) {
      return onToast(`Title must be ${FORUM_LIMITS.titleMin}–${FORUM_LIMITS.titleMax} characters.`);
    }
    if (cleanBody.length < FORUM_LIMITS.bodyMin || cleanBody.length > FORUM_LIMITS.bodyMax) {
      return onToast(`Message must be ${FORUM_LIMITS.bodyMin}–${FORUM_LIMITS.bodyMax} characters.`);
    }
    setIsBusy(true);
    const res = await createForumPost(cleanTitle, postCategory, cleanBody);
    setIsBusy(false);
    if (!res.ok) {
      setError(res.error ?? 'Could not publish post.');
      return onToast(res.error ?? 'Could not publish post.');
    }
    setTitle('');
    setBody('');
    onToast('Topic published');
    await loadForum();
  };

  const handleSaveEditPost = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!editingPost) return;
    setIsBusy(true);
    const res = await updateForumPost(editingPost.id, editTitle, editCategory, editBody);
    setIsBusy(false);
    if (!res.ok) return onToast(res.error ?? 'Could not update post.');
    setEditingPost(null);
    onToast('Post updated');
    await loadForum();
  };

  const handleConfirmDelete = async () => {
    if (!confirmDelete) return;
    setIsBusy(true);
    const res =
      confirmDelete.type === 'post'
        ? await deleteForumPost(confirmDelete.id)
        : await deleteForumReply(confirmDelete.id);
    setIsBusy(false);
    setConfirmDelete(null);
    if (!res.ok) return onToast(res.error ?? 'Could not delete item.');
    onToast(confirmDelete.type === 'post' ? 'Post deleted' : 'Reply deleted');
    await loadForum();
  };

  const handleTogglePin = async (topic: ForumTopic) => {
    setIsBusy(true);
    const res = await setForumPostPinned(topic.id, !topic.isPinned);
    setIsBusy(false);
    if (!res.ok) return onToast(res.error ?? 'Only an admin can pin or unpin posts.');
    onToast(topic.isPinned ? 'Post unpinned' : 'Post pinned');
    await loadForum();
  };

  const handleToggleLike = async (topic: ForumTopic) => {
    const nextLike = !topic.likedByMe;
    setIsBusy(true);
    const res = await setForumLike(topic.id, currentUserId, nextLike);
    setIsBusy(false);
    if (!res.ok) return onToast(res.error ?? 'Could not update like.');
    await loadForum();
  };

  const handleAddReply = async (postId: string) => {
    const val = (replyDrafts[postId] ?? '').trim();
    if (val.length < FORUM_LIMITS.replyMin || val.length > FORUM_LIMITS.replyMax) {
      return onToast(`Reply must be ${FORUM_LIMITS.replyMin}–${FORUM_LIMITS.replyMax} characters.`);
    }
    setIsBusy(true);
    const res = await createForumReply(postId, val);
    setIsBusy(false);
    if (!res.ok) return onToast(res.error ?? 'Could not post reply.');
    setReplyDrafts((prev) => ({ ...prev, [postId]: '' }));
    await loadForum();
  };

  const handleSaveEditReply = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!editingReply) return;
    setIsBusy(true);
    const res = await updateForumReply(editingReply.id, editReplyBody);
    setIsBusy(false);
    if (!res.ok) return onToast(res.error ?? 'Could not update reply.');
    setEditingReply(null);
    onToast('Reply updated');
    await loadForum();
  };

  const handleSubmitReport = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!reportTarget) return;
    const clean = reportReason.trim();
    if (clean.length < FORUM_LIMITS.reportMin || clean.length > FORUM_LIMITS.reportMax) {
      return onToast(`Reason must be ${FORUM_LIMITS.reportMin}–${FORUM_LIMITS.reportMax} characters.`);
    }
    setIsBusy(true);
    const res = await submitForumReport(
      reportTarget.targetType,
      reportTarget.postId,
      reportTarget.replyId,
      clean,
    );
    setIsBusy(false);
    if (!res.ok) return onToast(res.error ?? 'Could not submit report.');
    setReportTarget(null);
    setReportReason('');
    onToast('Report submitted for admin review');
    if (isAdmin) void loadReports();
  };

  return (
    <div className="space-y-4">
      <div className="rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-5 space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h3 className="font-bold text-sm">Start a Community Topic</h3>
          <div className="flex items-center gap-2">
            {isAdmin && (
              <button
                type="button"
                onClick={() => {
                  setReportsOpen(true);
                  void loadReports();
                }}
                className="inline-flex items-center gap-1.5 rounded-xl border border-slate-300 dark:border-navy-outline px-3 py-1.5 text-xs font-semibold hover:bg-slate-50 dark:hover:bg-navy-card"
              >
                <Flag className="w-3.5 h-3.5" />
                {openReportsCount > 0 ? `Reports (${openReportsCount})` : 'Reports'}
              </button>
            )}
            <button
              type="button"
              onClick={() => void loadForum()}
              disabled={isLoading}
              className="inline-flex items-center gap-1.5 rounded-xl border border-slate-300 dark:border-navy-outline px-3 py-1.5 text-xs font-semibold disabled:opacity-50"
            >
              <RefreshCw className={`w-3.5 h-3.5 ${isLoading ? 'animate-spin' : ''}`} />
              Refresh
            </button>
          </div>
        </div>
        <form onSubmit={handleCreatePost} className="space-y-2.5">
          <div className="space-y-1">
            <input
              value={title}
              maxLength={FORUM_LIMITS.titleMax}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="Topic title..."
              className="w-full rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-2 text-sm"
            />
            <div className="text-[11px] text-slate-400 text-right">
              {title.length}/{FORUM_LIMITS.titleMax}
            </div>
          </div>
          <div className="flex flex-wrap gap-1.5">
            {allowedPostCategories.map((c) => (
              <button
                key={c}
                type="button"
                onClick={() => setPostCategory(c)}
                className={`px-3 py-1 rounded-full text-xs font-semibold ${
                  postCategory === c
                    ? 'bg-brand text-white'
                    : 'bg-slate-100 dark:bg-navy-card text-slate-600 dark:text-slate-300'
                }`}
              >
                {c}
              </button>
            ))}
          </div>
          <div className="space-y-1">
            <textarea
              value={body}
              maxLength={FORUM_LIMITS.bodyMax}
              onChange={(e) => setBody(e.target.value)}
              placeholder="Share your integration question or tip..."
              rows={3}
              className="w-full rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-4 py-2 text-sm"
            />
            <div className="text-[11px] text-slate-400 text-right">
              {body.length}/{FORUM_LIMITS.bodyMax}
            </div>
          </div>
          <button
            type="submit"
            disabled={
              isBusy ||
              title.trim().length < FORUM_LIMITS.titleMin ||
              body.trim().length < FORUM_LIMITS.bodyMin
            }
            className="rounded-xl bg-brand text-white px-4 py-2 text-xs font-semibold disabled:opacity-50"
          >
            {isBusy ? 'Publishing...' : 'Publish Topic'}
          </button>
        </form>
      </div>

      <div className="flex flex-wrap gap-2">
        {CATEGORIES.map((c) => (
          <button
            key={c}
            type="button"
            onClick={() => setCat(c)}
            className={`px-3 py-1.5 rounded-full text-xs font-semibold ${
              cat === c
                ? 'bg-brand text-white'
                : 'bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline'
            }`}
          >
            {c}
          </button>
        ))}
      </div>

      {isLoading ? (
        <div className="rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-8 text-center text-sm text-slate-500">
          Loading community discussions...
        </div>
      ) : error ? (
        <div className="rounded-2xl bg-red-50 dark:bg-red-950/30 border border-red-200 dark:border-red-900 p-6 text-center space-y-3">
          <p className="text-sm text-red-700 dark:text-red-300">{error}</p>
          <button
            type="button"
            onClick={() => void loadForum()}
            className="inline-flex items-center gap-1.5 rounded-xl border border-red-300 dark:border-red-800 px-4 py-2 text-xs font-semibold text-red-700 dark:text-red-300"
          >
            <RefreshCw className="w-3.5 h-3.5" /> Retry
          </button>
        </div>
      ) : visible.length === 0 ? (
        <div className="rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-8 text-center space-y-2">
          <MessageSquare className="w-8 h-8 mx-auto text-brand/70" />
          <div className="font-bold text-sm">
            {cat === 'All' ? 'No forum posts yet' : `No posts in ${cat} yet`}
          </div>
          <p className="text-xs text-slate-500">
            Be the first to share a question, tip, or update with the community.
          </p>
        </div>
      ) : (
        <div className="space-y-4">
          {visible.map((t) => {
            const isOwner = Boolean(currentUserId && t.userId === currentUserId);
            const canDelete = isOwner || isAdmin;
            const draft = replyDrafts[t.id] ?? '';
            return (
              <div
                key={t.id}
                className="rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-5 space-y-3"
              >
                <div className="flex items-center gap-2 text-xs">
                  {t.isPinned && <Pin className="w-3.5 h-3.5 text-brand" />}
                  <span className="px-2.5 py-0.5 rounded-full bg-brand-light dark:bg-brand-dark/40 text-brand font-semibold">
                    {t.category}
                  </span>
                  <span className="text-slate-400 ml-auto">
                    {t.isEdited ? `${t.createdAt} • edited` : t.createdAt}
                  </span>
                </div>
                <h4 className="font-bold">{t.title}</h4>
                <p className="text-sm text-slate-600 dark:text-slate-300 whitespace-pre-wrap break-words">
                  {t.body}
                </p>
                <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-slate-500">
                  <span>by {t.author}</span>
                  <div className="flex items-center gap-1">
                    {isAdmin && (
                      <button
                        type="button"
                        onClick={() => void handleTogglePin(t)}
                        disabled={isBusy}
                        title={t.isPinned ? 'Unpin post' : 'Pin post'}
                        className="p-2 rounded-lg hover:bg-slate-100 dark:hover:bg-navy-card"
                      >
                        <Pin className={`w-4 h-4 ${t.isPinned ? 'text-brand fill-brand' : ''}`} />
                      </button>
                    )}
                    {isOwner && (
                      <button
                        type="button"
                        onClick={() => {
                          setEditingPost(t);
                          setEditTitle(t.title);
                          setEditCategory(t.category);
                          setEditBody(t.body);
                        }}
                        disabled={isBusy}
                        title="Edit post"
                        className="p-2 rounded-lg hover:bg-slate-100 dark:hover:bg-navy-card"
                      >
                        <Pencil className="w-4 h-4" />
                      </button>
                    )}
                    {canDelete && (
                      <button
                        type="button"
                        onClick={() => setConfirmDelete({ type: 'post', id: t.id, label: 'post' })}
                        disabled={isBusy}
                        title="Delete post"
                        className="p-2 rounded-lg text-red-500 hover:bg-red-50 dark:hover:bg-red-950/40"
                      >
                        <Trash2 className="w-4 h-4" />
                      </button>
                    )}
                    {!isOwner && (
                      <button
                        type="button"
                        onClick={() => {
                          setReportTarget({
                            targetType: 'post',
                            postId: t.id,
                            replyId: null,
                            label: 'Post',
                          });
                          setReportReason('');
                        }}
                        disabled={isBusy}
                        title="Report post"
                        className="p-2 rounded-lg hover:bg-slate-100 dark:hover:bg-navy-card"
                      >
                        <Flag className="w-4 h-4" />
                      </button>
                    )}
                    <button
                      type="button"
                      onClick={() => void handleToggleLike(t)}
                      disabled={isBusy}
                      className={`inline-flex items-center gap-1 px-2 py-1.5 rounded-lg font-semibold ${
                        t.likedByMe ? 'text-red-500' : ''
                      }`}
                    >
                      <Heart className={`w-4 h-4 ${t.likedByMe ? 'fill-red-500' : ''}`} /> {t.likes}
                    </button>
                  </div>
                </div>

                {t.replies.map((r) => {
                  const isReplyOwner = Boolean(currentUserId && r.userId === currentUserId);
                  const canDeleteReply = isReplyOwner || isAdmin;
                  return (
                    <div
                      key={r.id}
                      className="rounded-xl bg-slate-50 dark:bg-navy-card px-3 py-2 text-xs space-y-1"
                    >
                      <div className="flex items-center justify-between gap-2">
                        <div>
                          <span className="font-semibold">{r.author}</span>{' '}
                          <span className="text-slate-400">
                            • {r.isEdited ? `${r.createdAt} (edited)` : r.createdAt}
                          </span>
                        </div>
                        <div className="flex items-center gap-0.5">
                          {isReplyOwner && (
                            <button
                              type="button"
                              onClick={() => {
                                setEditingReply(r);
                                setEditReplyBody(r.body);
                              }}
                              title="Edit reply"
                              className="p-1.5 rounded hover:bg-slate-200 dark:hover:bg-navy-outline"
                            >
                              <Pencil className="w-3.5 h-3.5" />
                            </button>
                          )}
                          {canDeleteReply && (
                            <button
                              type="button"
                              onClick={() => setConfirmDelete({ type: 'reply', id: r.id, label: 'reply' })}
                              title="Delete reply"
                              className="p-1.5 rounded text-red-500 hover:bg-red-100 dark:hover:bg-red-950/40"
                            >
                              <Trash2 className="w-3.5 h-3.5" />
                            </button>
                          )}
                          {!isReplyOwner && (
                            <button
                              type="button"
                              onClick={() => {
                                setReportTarget({
                                  targetType: 'reply',
                                  postId: t.id,
                                  replyId: r.id,
                                  label: 'Reply',
                                });
                                setReportReason('');
                              }}
                              title="Report reply"
                              className="p-1.5 rounded hover:bg-slate-200 dark:hover:bg-navy-outline"
                            >
                              <Flag className="w-3.5 h-3.5" />
                            </button>
                          )}
                        </div>
                      </div>
                      <p className="whitespace-pre-wrap break-words">{r.body}</p>
                    </div>
                  );
                })}

                <form
                  onSubmit={(e) => {
                    e.preventDefault();
                    void handleAddReply(t.id);
                  }}
                  className="space-y-1"
                >
                  <div className="flex gap-2">
                    <input
                      value={draft}
                      maxLength={FORUM_LIMITS.replyMax}
                      onChange={(e) => setReplyDrafts((prev) => ({ ...prev, [t.id]: e.target.value }))}
                      placeholder="Write a reply and press Enter..."
                      className="flex-1 rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-3 py-2 text-xs"
                    />
                    <button
                      type="submit"
                      disabled={isBusy || draft.trim().length < FORUM_LIMITS.replyMin}
                      className="rounded-xl bg-slate-100 dark:bg-navy-card px-3 py-2 disabled:opacity-50"
                      aria-label="Send reply"
                    >
                      <Send className="w-3.5 h-3.5" />
                    </button>
                  </div>
                  <div className="text-[11px] text-slate-400 text-right">
                    {draft.length}/{FORUM_LIMITS.replyMax}
                  </div>
                </form>
              </div>
            );
          })}
        </div>
      )}

      {/* Edit Post Modal */}
      {editingPost && (
        <div className="fixed inset-0 z-50 bg-slate-950/60 backdrop-blur-sm flex items-center justify-center p-4">
          <form
            onSubmit={handleSaveEditPost}
            className="w-full max-w-md rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-5 space-y-3 shadow-2xl"
          >
            <div className="flex items-center justify-between">
              <h3 className="font-bold text-base">Edit Post</h3>
              <button type="button" onClick={() => setEditingPost(null)} className="p-1">
                <X className="w-4 h-4" />
              </button>
            </div>
            <input
              value={editTitle}
              maxLength={FORUM_LIMITS.titleMax}
              onChange={(e) => setEditTitle(e.target.value)}
              className="w-full rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-3 py-2 text-sm"
            />
            <div className="flex flex-wrap gap-1.5">
              {allowedPostCategories.map((c) => (
                <button
                  key={c}
                  type="button"
                  onClick={() => setEditCategory(c)}
                  className={`px-3 py-1 rounded-full text-xs font-semibold ${
                    editCategory === c
                      ? 'bg-brand text-white'
                      : 'bg-slate-100 dark:bg-navy-card'
                  }`}
                >
                  {c}
                </button>
              ))}
            </div>
            <textarea
              value={editBody}
              maxLength={FORUM_LIMITS.bodyMax}
              onChange={(e) => setEditBody(e.target.value)}
              rows={4}
              className="w-full rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-3 py-2 text-sm"
            />
            <div className="text-[11px] text-slate-400 text-right">
              {editBody.length}/{FORUM_LIMITS.bodyMax}
            </div>
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setEditingPost(null)}
                className="rounded-xl border border-slate-300 dark:border-navy-outline px-4 py-2 text-xs font-semibold"
              >
                Cancel
              </button>
              <button
                type="submit"
                disabled={
                  isBusy ||
                  editTitle.trim().length < FORUM_LIMITS.titleMin ||
                  editBody.trim().length < FORUM_LIMITS.bodyMin
                }
                className="rounded-xl bg-brand text-white px-4 py-2 text-xs font-semibold disabled:opacity-50"
              >
                Save Changes
              </button>
            </div>
          </form>
        </div>
      )}

      {/* Edit Reply Modal */}
      {editingReply && (
        <div className="fixed inset-0 z-50 bg-slate-950/60 backdrop-blur-sm flex items-center justify-center p-4">
          <form
            onSubmit={handleSaveEditReply}
            className="w-full max-w-md rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-5 space-y-3 shadow-2xl"
          >
            <h3 className="font-bold text-base">Edit Reply</h3>
            <textarea
              value={editReplyBody}
              maxLength={FORUM_LIMITS.replyMax}
              onChange={(e) => setEditReplyBody(e.target.value)}
              rows={3}
              className="w-full rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-3 py-2 text-sm"
            />
            <div className="text-[11px] text-slate-400 text-right">
              {editReplyBody.length}/{FORUM_LIMITS.replyMax}
            </div>
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setEditingReply(null)}
                className="rounded-xl border border-slate-300 dark:border-navy-outline px-4 py-2 text-xs font-semibold"
              >
                Cancel
              </button>
              <button
                type="submit"
                disabled={isBusy || editReplyBody.trim().length < FORUM_LIMITS.replyMin}
                className="rounded-xl bg-brand text-white px-4 py-2 text-xs font-semibold disabled:opacity-50"
              >
                Save
              </button>
            </div>
          </form>
        </div>
      )}

      {/* Delete Confirmation Modal */}
      {confirmDelete && (
        <div className="fixed inset-0 z-50 bg-slate-950/60 backdrop-blur-sm flex items-center justify-center p-4">
          <div className="w-full max-w-sm rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-6 space-y-4 shadow-2xl">
            <h3 className="font-bold text-base">Delete this {confirmDelete.label}?</h3>
            <p className="text-sm text-slate-600 dark:text-slate-300">
              This action cannot be undone.
            </p>
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setConfirmDelete(null)}
                className="rounded-xl border border-slate-300 dark:border-navy-outline px-4 py-2 text-xs font-semibold"
              >
                Cancel
              </button>
              <button
                type="button"
                disabled={isBusy}
                onClick={() => void handleConfirmDelete()}
                className="rounded-xl bg-red-600 text-white px-4 py-2 text-xs font-semibold disabled:opacity-50"
              >
                Delete
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Report Modal */}
      {reportTarget && (
        <div className="fixed inset-0 z-50 bg-slate-950/60 backdrop-blur-sm flex items-center justify-center p-4">
          <form
            onSubmit={handleSubmitReport}
            className="w-full max-w-md rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-5 space-y-3 shadow-2xl"
          >
            <h3 className="font-bold text-base">Report {reportTarget.label}</h3>
            <p className="text-xs text-slate-500">Tell the admin why this should be reviewed.</p>
            <div className="flex flex-wrap gap-1.5">
              {REPORT_PRESETS.map((preset) => (
                <button
                  key={preset}
                  type="button"
                  onClick={() => setReportReason(preset)}
                  className={`px-3 py-1 rounded-full text-xs font-semibold ${
                    reportReason === preset ? 'bg-brand text-white' : 'bg-slate-100 dark:bg-navy-card'
                  }`}
                >
                  {preset}
                </button>
              ))}
            </div>
            <textarea
              value={reportReason}
              maxLength={FORUM_LIMITS.reportMax}
              onChange={(e) => setReportReason(e.target.value)}
              rows={3}
              placeholder="Describe the issue..."
              className="w-full rounded-xl border border-slate-300 dark:border-navy-outline bg-transparent px-3 py-2 text-sm"
            />
            <div className="text-[11px] text-slate-400 text-right">
              {reportReason.length}/{FORUM_LIMITS.reportMax}
            </div>
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setReportTarget(null)}
                className="rounded-xl border border-slate-300 dark:border-navy-outline px-4 py-2 text-xs font-semibold"
              >
                Cancel
              </button>
              <button
                type="submit"
                disabled={isBusy || reportReason.trim().length < FORUM_LIMITS.reportMin}
                className="rounded-xl bg-red-600 text-white px-4 py-2 text-xs font-semibold disabled:opacity-50"
              >
                Submit Report
              </button>
            </div>
          </form>
        </div>
      )}

      {/* Admin Reports Modal */}
      {reportsOpen && (
        <div className="fixed inset-0 z-50 bg-slate-950/60 backdrop-blur-sm flex items-center justify-center p-4">
          <div className="w-full max-w-lg rounded-2xl bg-white dark:bg-navy-surface border border-slate-200 dark:border-navy-outline p-5 space-y-3 shadow-2xl max-h-[80vh] overflow-y-auto">
            <div className="flex items-center justify-between">
              <h3 className="font-bold text-base">Moderation Reports</h3>
              <button type="button" onClick={() => setReportsOpen(false)} className="p-1">
                <X className="w-4 h-4" />
              </button>
            </div>
            {reportsLoading ? (
              <p className="text-sm text-slate-500 py-6 text-center">Loading reports...</p>
            ) : reportsError ? (
              <div className="text-center space-y-2 py-4">
                <p className="text-xs text-red-500">{reportsError}</p>
                <button
                  type="button"
                  onClick={() => void loadReports()}
                  className="rounded-xl border border-slate-300 dark:border-navy-outline px-3 py-1.5 text-xs font-semibold"
                >
                  Retry
                </button>
              </div>
            ) : reports.length === 0 ? (
              <p className="text-sm text-slate-500 py-6 text-center">No reports to review.</p>
            ) : (
              <div className="space-y-2.5">
                {reports.map((r) => (
                  <div
                    key={r.id}
                    className="rounded-xl bg-slate-50 dark:bg-navy-card p-3 space-y-1.5 text-xs"
                  >
                    <div className="flex items-center justify-between">
                      <span className="font-bold uppercase">
                        {r.targetType} • {r.status}
                      </span>
                      <span className="text-slate-400">{r.createdAt}</span>
                    </div>
                    <p>{r.reason}</p>
                    {r.status === 'open' && (
                      <div className="flex gap-2 pt-1">
                        <button
                          type="button"
                          onClick={async () => {
                            const res = await updateForumReportStatus(r.id, 'reviewed');
                            if (!res.ok) return onToast(res.error ?? 'Could not update report.');
                            void loadReports();
                          }}
                          className="text-brand font-semibold hover:underline"
                        >
                          Mark Reviewed
                        </button>
                        <button
                          type="button"
                          onClick={async () => {
                            const res = await updateForumReportStatus(r.id, 'dismissed');
                            if (!res.ok) return onToast(res.error ?? 'Could not update report.');
                            void loadReports();
                          }}
                          className="text-slate-500 font-semibold hover:underline"
                        >
                          Dismiss
                        </button>
                      </div>
                    )}
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>
      )}
    </div>
  );
};
