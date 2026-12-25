// Tiny GitHub REST client. Works in Node 22+ and Cloudflare Workers (both have fetch).

export const LABELS = {
  idea: { name: 'idea', color: 'a371f7', description: 'An idea to discuss, not planned yet' },
  todo: { name: 'todo', color: '1f6feb', description: 'Planned work' },
  doing: { name: 'doing', color: 'f0883e', description: 'Someone is working on it now' },
};

// Priority labels. Exactly one per issue; none means "not rated yet".
export const PRIORITIES = {
  high: { name: 'priority: high', color: 'd73a4a', description: 'Do this first', emoji: '🔴', rank: 0 },
  medium: { name: 'priority: medium', color: 'fbca04', description: 'Do this soon', emoji: '🟡', rank: 1 },
  low: { name: 'priority: low', color: '0e8a16', description: 'Nice to have', emoji: '🟢', rank: 2 },
};

// Who an item is meant for. Optional; anyone may still pick up an item with no owner label.
// `login` maps the GitHub account to the person (used by tools/todo.mjs).
export const OWNERS = {
  lucas: { name: 'for-lucas', color: '5319e7', description: 'Meant for Lucas (v1dd7) and his assistant', login: 'v1dd7', person: 'Lucas' },
  marc: { name: 'for-marc', color: '0052cc', description: 'Meant for Marc (Maltenn) and his assistant', login: 'Maltenn', person: 'Marc' },
};

export const labelNames = (issue) => issue.labels.map((l) => (typeof l === 'string' ? l : l.name));

export function priorityOf(issue) {
  const names = labelNames(issue);
  return Object.keys(PRIORITIES).find((k) => names.includes(PRIORITIES[k].name)) ?? null;
}

export const priorityRank = (issue) => (priorityOf(issue) ? PRIORITIES[priorityOf(issue)].rank : 3);

export function github(token, repo, fetchImpl = fetch) {
  async function call(method, path, body) {
    const res = await fetchImpl(`https://api.github.com${path}`, {
      method,
      headers: {
        Authorization: `Bearer ${token}`,
        Accept: 'application/vnd.github+json',
        'X-GitHub-Api-Version': '2022-11-28',
        'User-Agent': 'skyblockultimate-discord',
        ...(body ? { 'Content-Type': 'application/json' } : {}),
      },
      body: body ? JSON.stringify(body) : undefined,
    });
    if (!res.ok) {
      const text = await res.text();
      throw new Error(`GitHub ${method} ${path} failed: ${res.status} ${text.slice(0, 200)}`);
    }
    return res.status === 204 ? null : res.json();
  }
  // Every page of a list (pull requests share the pages of the issues API). Stops at 2,000 entries.
  async function all(path) {
    const out = [];
    for (let page = 1; page <= 20; page++) {
      const part = await call('GET', `${path}&per_page=100&page=${page}`);
      out.push(...part);
      if (part.length < 100) break;
    }
    return out;
  }
  const r = `/repos/${repo}`;
  return {
    call,
    createIssue: (title, body, labels) => call('POST', `${r}/issues`, { title, body, labels }),
    getIssue: (n) => call('GET', `${r}/issues/${n}`),
    updateIssue: (n, patch) => call('PATCH', `${r}/issues/${n}`, patch),
    comment: (n, body) => call('POST', `${r}/issues/${n}/comments`, { body }),
    addLabels: (n, labels) => call('POST', `${r}/issues/${n}/labels`, { labels }),
    addAssignees: (n, assignees) => call('POST', `${r}/issues/${n}/assignees`, { assignees }),
    removeAssignees: (n, assignees) => call('DELETE', `${r}/issues/${n}/assignees`, { assignees }),
    me: () => call('GET', '/user'),
    // A JSON file from the default branch, or null if it does not exist.
    fileJson: async (path) => {
      try {
        const f = await call('GET', `${r}/contents/${path}`);
        return JSON.parse(new TextDecoder().decode(Uint8Array.from(atob(f.content.replace(/\n/g, '')), (c) => c.charCodeAt(0))));
      } catch (e) {
        if (String(e.message).includes(' 404 ')) return null;
        throw e;
      }
    },
    // Pull requests also come back from the issues API; drop them.
    openIssues: async () =>
      (await all(`${r}/issues?state=open`)).filter((i) => !i.pull_request),
    closedSince: async (sinceIso) =>
      (await all(`${r}/issues?state=closed&sort=updated&since=${sinceIso}`))
        .filter((i) => !i.pull_request && i.state_reason !== 'not_planned' && i.closed_at >= sinceIso),
    recentCommits: (n = 5) => call('GET', `${r}/commits?per_page=${n}`),
  };
}
