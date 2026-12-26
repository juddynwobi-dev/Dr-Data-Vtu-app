-- =============================================================================
-- Dr Data Community Forum Schema, Triggers & Zero-Trust Row Level Security
-- =============================================================================
-- Run this script once in the Supabase SQL Editor (Dashboard -> SQL Editor).
-- It creates:
--   1. public.forum_admins   (admin registry, seeded with juddynwobi@gmail.com)
--   2. public.forum_posts    (topics, pinned flag, category & length checks)
--   3. public.forum_replies  (replies linked to posts, length checks)
--   4. public.forum_likes    (one like per user per post via composite PK)
--   5. public.forum_reports  (user-submitted moderation reports, admin-only read)
--
-- Security guarantees enforced at the database layer:
--   - Anonymous (anon) access is completely revoked on every table & function.
--   - Only logged-in (authenticated) users can read and post.
--   - Triggers force user_id = auth.uid() and author_name from the user's
--     display name (never email or phone number), preventing impersonation.
--   - Only admins in public.forum_admins can create Announcements, pin/unpin
--     posts, delete other users' posts/replies, or read/manage reports.
--   - Users can edit or delete only their own posts and replies.
--   - Likes are strictly one row per (post_id, user_id); counts come from
--     public.forum_likes.
-- =============================================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- -----------------------------------------------------------------------------
-- 1. Admin Registry & Helper Functions
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.forum_admins (
    user_id    UUID PRIMARY KEY REFERENCES auth.users(id) ON DELETE CASCADE,
    note       TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Seed the owner account as forum admin (safe to re-run).
INSERT INTO public.forum_admins (user_id, note)
SELECT id, 'Primary forum admin'
FROM auth.users
WHERE lower(email) = 'juddynwobi@gmail.com'
ON CONFLICT (user_id) DO NOTHING;

-- Helper: true iff the current authenticated user is in public.forum_admins.
CREATE OR REPLACE FUNCTION public.is_forum_admin()
RETURNS BOOLEAN
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public, auth
AS $$
    SELECT auth.uid() IS NOT NULL
       AND EXISTS (
           SELECT 1
           FROM public.forum_admins a
           WHERE a.user_id = auth.uid()
       );
$$;

-- Helper: resolve a safe public display name for the logged-in user.
-- Never returns emails or phone numbers.
CREATE OR REPLACE FUNCTION public.resolve_forum_author_name()
RETURNS TEXT
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = public, auth
AS $$
DECLARE
    uid       UUID := auth.uid();
    candidate TEXT;
    digits    TEXT;
BEGIN
    IF uid IS NULL THEN
        RETURN 'Member';
    END IF;

    -- 1. Check public.profiles.full_name (if present)
    BEGIN
        EXECUTE 'SELECT full_name FROM public.profiles WHERE id = $1 LIMIT 1'
           INTO candidate
          USING uid;
    EXCEPTION WHEN undefined_table OR undefined_column THEN
        candidate := NULL;
    END;

    -- 2. Fallback to public.users.full_name (if present)
    IF candidate IS NULL OR btrim(candidate) = '' THEN
        BEGIN
            EXECUTE 'SELECT full_name FROM public.users WHERE id = $1 LIMIT 1'
               INTO candidate
              USING uid;
        EXCEPTION WHEN undefined_table OR undefined_column THEN
            candidate := NULL;
        END;
    END IF;

    -- 3. Fallback to auth.users metadata full_name / fullname
    IF candidate IS NULL OR btrim(candidate) = '' THEN
        SELECT COALESCE(
            NULLIF(btrim(raw_user_meta_data ->> 'full_name'), ''),
            NULLIF(btrim(raw_user_meta_data ->> 'fullname'), '')
        )
        INTO candidate
        FROM auth.users
        WHERE id = uid;
    END IF;

    candidate := btrim(COALESCE(candidate, ''));

    -- Never expose emails or phone numbers as author_name
    IF candidate = '' OR position('@' IN candidate) > 0 THEN
        RETURN 'Member';
    END IF;

    digits := regexp_replace(candidate, '[^0-9]', '', 'g');
    IF candidate ~ '^[+0-9()\s\-]+$' AND char_length(digits) >= 7 THEN
        RETURN 'Member';
    END IF;

    RETURN left(candidate, 80);
END;
$$;

-- -----------------------------------------------------------------------------
-- 2. Forum Posts
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.forum_posts (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    author_name TEXT NOT NULL CHECK (char_length(btrim(author_name)) BETWEEN 1 AND 80),
    title       TEXT NOT NULL CHECK (char_length(btrim(title)) BETWEEN 3 AND 120),
    category    TEXT NOT NULL CHECK (category IN ('Announcements', 'Integrations', 'Troubleshooting', 'General')),
    body        TEXT NOT NULL CHECK (char_length(btrim(body)) BETWEEN 5 AND 2000),
    is_pinned   BOOLEAN NOT NULL DEFAULT false,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_forum_posts_pinned_created
    ON public.forum_posts (is_pinned DESC, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_forum_posts_category
    ON public.forum_posts (category, created_at DESC);

CREATE OR REPLACE FUNCTION public.forum_posts_before_insert()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, auth
AS $$
BEGIN
    IF auth.uid() IS NULL THEN
        RAISE EXCEPTION 'Authentication required to create a post' USING ERRCODE = '42501';
    END IF;

    NEW.user_id     := auth.uid();
    NEW.author_name := public.resolve_forum_author_name();
    NEW.title       := btrim(NEW.title);
    NEW.body        := btrim(NEW.body);
    NEW.created_at  := now();
    NEW.updated_at  := now();

    IF NEW.category = 'Announcements' AND NOT public.is_forum_admin() THEN
        RAISE EXCEPTION 'Only an admin can create Announcements' USING ERRCODE = '42501';
    END IF;

    IF COALESCE(NEW.is_pinned, false) AND NOT public.is_forum_admin() THEN
        RAISE EXCEPTION 'Only an admin can pin posts' USING ERRCODE = '42501';
    END IF;

    NEW.is_pinned := COALESCE(NEW.is_pinned, false);
    RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION public.forum_posts_before_update()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, auth
AS $$
DECLARE
    is_admin BOOLEAN := public.is_forum_admin();
    is_owner BOOLEAN := (auth.uid() = OLD.user_id);
BEGIN
    IF auth.uid() IS NULL THEN
        RAISE EXCEPTION 'Authentication required' USING ERRCODE = '42501';
    END IF;

    -- Immutable identity fields
    NEW.id          := OLD.id;
    NEW.user_id     := OLD.user_id;
    NEW.author_name := OLD.author_name;
    NEW.created_at  := OLD.created_at;
    NEW.title       := btrim(NEW.title);
    NEW.body        := btrim(NEW.body);
    NEW.updated_at  := now();

    IF NEW.is_pinned IS DISTINCT FROM OLD.is_pinned AND NOT is_admin THEN
        RAISE EXCEPTION 'Only an admin can pin or unpin posts' USING ERRCODE = '42501';
    END IF;

    IF (NEW.category = 'Announcements' OR OLD.category = 'Announcements')
       AND NEW.category IS DISTINCT FROM OLD.category
       AND NOT is_admin THEN
        RAISE EXCEPTION 'Only an admin can use the Announcements category' USING ERRCODE = '42501';
    END IF;

    -- Only the author can edit title, category, or body (admins can still pin/unpin others' posts).
    IF NOT is_owner AND (
        NEW.title IS DISTINCT FROM OLD.title OR
        NEW.body IS DISTINCT FROM OLD.body OR
        NEW.category IS DISTINCT FROM OLD.category
    ) THEN
        RAISE EXCEPTION 'You can only edit your own posts' USING ERRCODE = '42501';
    END IF;

    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_forum_posts_before_insert ON public.forum_posts;
CREATE TRIGGER trg_forum_posts_before_insert
    BEFORE INSERT ON public.forum_posts
    FOR EACH ROW EXECUTE FUNCTION public.forum_posts_before_insert();

DROP TRIGGER IF EXISTS trg_forum_posts_before_update ON public.forum_posts;
CREATE TRIGGER trg_forum_posts_before_update
    BEFORE UPDATE ON public.forum_posts
    FOR EACH ROW EXECUTE FUNCTION public.forum_posts_before_update();

-- -----------------------------------------------------------------------------
-- 3. Forum Replies
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.forum_replies (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    post_id     UUID NOT NULL REFERENCES public.forum_posts(id) ON DELETE CASCADE,
    user_id     UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    author_name TEXT NOT NULL CHECK (char_length(btrim(author_name)) BETWEEN 1 AND 80),
    body        TEXT NOT NULL CHECK (char_length(btrim(body)) BETWEEN 1 AND 600),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_forum_replies_post_created
    ON public.forum_replies (post_id, created_at ASC);

CREATE OR REPLACE FUNCTION public.forum_replies_before_insert()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, auth
AS $$
BEGIN
    IF auth.uid() IS NULL THEN
        RAISE EXCEPTION 'Authentication required to reply' USING ERRCODE = '42501';
    END IF;

    NEW.user_id     := auth.uid();
    NEW.author_name := public.resolve_forum_author_name();
    NEW.body        := btrim(NEW.body);
    NEW.created_at  := now();
    NEW.updated_at  := now();
    RETURN NEW;
END;
$$;

CREATE OR REPLACE FUNCTION public.forum_replies_before_update()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, auth
AS $$
BEGIN
    IF auth.uid() IS NULL OR auth.uid() <> OLD.user_id THEN
        RAISE EXCEPTION 'You can only edit your own replies' USING ERRCODE = '42501';
    END IF;

    NEW.id          := OLD.id;
    NEW.post_id     := OLD.post_id;
    NEW.user_id     := OLD.user_id;
    NEW.author_name := OLD.author_name;
    NEW.created_at  := OLD.created_at;
    NEW.body        := btrim(NEW.body);
    NEW.updated_at  := now();
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_forum_replies_before_insert ON public.forum_replies;
CREATE TRIGGER trg_forum_replies_before_insert
    BEFORE INSERT ON public.forum_replies
    FOR EACH ROW EXECUTE FUNCTION public.forum_replies_before_insert();

DROP TRIGGER IF EXISTS trg_forum_replies_before_update ON public.forum_replies;
CREATE TRIGGER trg_forum_replies_before_update
    BEFORE UPDATE ON public.forum_replies
    FOR EACH ROW EXECUTE FUNCTION public.forum_replies_before_update();

-- -----------------------------------------------------------------------------
-- 4. Forum Likes (strictly one like per user per post)
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.forum_likes (
    post_id    UUID NOT NULL REFERENCES public.forum_posts(id) ON DELETE CASCADE,
    user_id    UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (post_id, user_id)
);

CREATE INDEX IF NOT EXISTS idx_forum_likes_post_id
    ON public.forum_likes (post_id);

CREATE OR REPLACE FUNCTION public.forum_likes_before_insert()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, auth
AS $$
BEGIN
    IF auth.uid() IS NULL THEN
        RAISE EXCEPTION 'Authentication required to like a post' USING ERRCODE = '42501';
    END IF;

    NEW.user_id    := auth.uid();
    NEW.created_at := now();
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_forum_likes_before_insert ON public.forum_likes;
CREATE TRIGGER trg_forum_likes_before_insert
    BEFORE INSERT ON public.forum_likes
    FOR EACH ROW EXECUTE FUNCTION public.forum_likes_before_insert();

-- -----------------------------------------------------------------------------
-- 5. Forum Reports (users submit, only admin can read/update/delete)
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.forum_reports (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    reporter_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    target_type TEXT NOT NULL CHECK (target_type IN ('post', 'reply')),
    post_id     UUID NOT NULL REFERENCES public.forum_posts(id) ON DELETE CASCADE,
    reply_id    UUID REFERENCES public.forum_replies(id) ON DELETE CASCADE,
    reason      TEXT NOT NULL CHECK (char_length(btrim(reason)) BETWEEN 5 AND 500),
    status      TEXT NOT NULL DEFAULT 'open' CHECK (status IN ('open', 'reviewed', 'dismissed')),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT forum_reports_target_consistency CHECK (
        (target_type = 'post' AND reply_id IS NULL) OR
        (target_type = 'reply' AND reply_id IS NOT NULL)
    )
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_forum_reports_unique_post
    ON public.forum_reports (reporter_id, post_id)
    WHERE target_type = 'post';

CREATE UNIQUE INDEX IF NOT EXISTS idx_forum_reports_unique_reply
    ON public.forum_reports (reporter_id, reply_id)
    WHERE target_type = 'reply';

CREATE INDEX IF NOT EXISTS idx_forum_reports_status_created
    ON public.forum_reports (status, created_at DESC);

CREATE OR REPLACE FUNCTION public.forum_reports_before_insert()
RETURNS TRIGGER
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, auth
AS $$
BEGIN
    IF auth.uid() IS NULL THEN
        RAISE EXCEPTION 'Authentication required to submit a report' USING ERRCODE = '42501';
    END IF;

    NEW.reporter_id := auth.uid();
    NEW.reason      := btrim(NEW.reason);
    NEW.status      := 'open';
    NEW.created_at  := now();
    RETURN NEW;
END;
$$;

DROP TRIGGER IF EXISTS trg_forum_reports_before_insert ON public.forum_reports;
CREATE TRIGGER trg_forum_reports_before_insert
    BEFORE INSERT ON public.forum_reports
    FOR EACH ROW EXECUTE FUNCTION public.forum_reports_before_insert();

-- -----------------------------------------------------------------------------
-- 6. Grants & Row Level Security
-- -----------------------------------------------------------------------------
ALTER TABLE public.forum_admins  ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.forum_posts   ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.forum_replies ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.forum_likes   ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.forum_reports ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON public.forum_admins  FROM PUBLIC, anon;
REVOKE ALL ON public.forum_posts   FROM PUBLIC, anon;
REVOKE ALL ON public.forum_replies FROM PUBLIC, anon;
REVOKE ALL ON public.forum_likes   FROM PUBLIC, anon;
REVOKE ALL ON public.forum_reports FROM PUBLIC, anon;

REVOKE ALL ON FUNCTION public.is_forum_admin()           FROM PUBLIC, anon;
REVOKE ALL ON FUNCTION public.resolve_forum_author_name() FROM PUBLIC, anon;

GRANT EXECUTE ON FUNCTION public.is_forum_admin() TO authenticated;

GRANT SELECT ON public.forum_admins TO authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON public.forum_posts   TO authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON public.forum_replies TO authenticated;
GRANT SELECT, INSERT, DELETE         ON public.forum_likes   TO authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON public.forum_reports TO authenticated;

-- forum_admins policies
DROP POLICY IF EXISTS forum_admins_select_own ON public.forum_admins;
CREATE POLICY forum_admins_select_own
    ON public.forum_admins FOR SELECT
    TO authenticated
    USING (user_id = auth.uid());

-- forum_posts policies
DROP POLICY IF EXISTS forum_posts_select_auth ON public.forum_posts;
CREATE POLICY forum_posts_select_auth
    ON public.forum_posts FOR SELECT
    TO authenticated
    USING (true);

DROP POLICY IF EXISTS forum_posts_insert_auth ON public.forum_posts;
CREATE POLICY forum_posts_insert_auth
    ON public.forum_posts FOR INSERT
    TO authenticated
    WITH CHECK (
        auth.uid() IS NOT NULL
        AND (category <> 'Announcements' OR public.is_forum_admin())
        AND (NOT is_pinned OR public.is_forum_admin())
    );

DROP POLICY IF EXISTS forum_posts_update_owner_or_admin ON public.forum_posts;
CREATE POLICY forum_posts_update_owner_or_admin
    ON public.forum_posts FOR UPDATE
    TO authenticated
    USING (user_id = auth.uid() OR public.is_forum_admin())
    WITH CHECK (
        (user_id = auth.uid() OR public.is_forum_admin())
        AND (category <> 'Announcements' OR public.is_forum_admin())
        AND (NOT is_pinned OR public.is_forum_admin())
    );

DROP POLICY IF EXISTS forum_posts_delete_owner_or_admin ON public.forum_posts;
CREATE POLICY forum_posts_delete_owner_or_admin
    ON public.forum_posts FOR DELETE
    TO authenticated
    USING (user_id = auth.uid() OR public.is_forum_admin());

-- forum_replies policies
DROP POLICY IF EXISTS forum_replies_select_auth ON public.forum_replies;
CREATE POLICY forum_replies_select_auth
    ON public.forum_replies FOR SELECT
    TO authenticated
    USING (true);

DROP POLICY IF EXISTS forum_replies_insert_auth ON public.forum_replies;
CREATE POLICY forum_replies_insert_auth
    ON public.forum_replies FOR INSERT
    TO authenticated
    WITH CHECK (auth.uid() IS NOT NULL);

DROP POLICY IF EXISTS forum_replies_update_owner ON public.forum_replies;
CREATE POLICY forum_replies_update_owner
    ON public.forum_replies FOR UPDATE
    TO authenticated
    USING (user_id = auth.uid())
    WITH CHECK (user_id = auth.uid());

DROP POLICY IF EXISTS forum_replies_delete_owner_or_admin ON public.forum_replies;
CREATE POLICY forum_replies_delete_owner_or_admin
    ON public.forum_replies FOR DELETE
    TO authenticated
    USING (user_id = auth.uid() OR public.is_forum_admin());

-- forum_likes policies
DROP POLICY IF EXISTS forum_likes_select_auth ON public.forum_likes;
CREATE POLICY forum_likes_select_auth
    ON public.forum_likes FOR SELECT
    TO authenticated
    USING (true);

DROP POLICY IF EXISTS forum_likes_insert_own ON public.forum_likes;
CREATE POLICY forum_likes_insert_own
    ON public.forum_likes FOR INSERT
    TO authenticated
    WITH CHECK (auth.uid() IS NOT NULL AND user_id = auth.uid());

DROP POLICY IF EXISTS forum_likes_delete_own ON public.forum_likes;
CREATE POLICY forum_likes_delete_own
    ON public.forum_likes FOR DELETE
    TO authenticated
    USING (user_id = auth.uid());

-- forum_reports policies (anyone logged in can submit; ONLY admin can read/update/delete)
DROP POLICY IF EXISTS forum_reports_insert_own ON public.forum_reports;
CREATE POLICY forum_reports_insert_own
    ON public.forum_reports FOR INSERT
    TO authenticated
    WITH CHECK (auth.uid() IS NOT NULL AND reporter_id = auth.uid());

DROP POLICY IF EXISTS forum_reports_select_admin ON public.forum_reports;
CREATE POLICY forum_reports_select_admin
    ON public.forum_reports FOR SELECT
    TO authenticated
    USING (public.is_forum_admin());

DROP POLICY IF EXISTS forum_reports_update_admin ON public.forum_reports;
CREATE POLICY forum_reports_update_admin
    ON public.forum_reports FOR UPDATE
    TO authenticated
    USING (public.is_forum_admin())
    WITH CHECK (public.is_forum_admin());

DROP POLICY IF EXISTS forum_reports_delete_admin ON public.forum_reports;
CREATE POLICY forum_reports_delete_admin
    ON public.forum_reports FOR DELETE
    TO authenticated
    USING (public.is_forum_admin());
