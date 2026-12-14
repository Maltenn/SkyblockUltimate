// Tiny GitHub REST client. Works in Node 22+ and Cloudflare Workers (both have fetch).

export const LABELS = {
  idea: { name: 'idea', color: 'a371f7', description: 'An idea to discuss, not planned yet' },
  todo: { name: 'todo', color: '1f6feb', description: 'Planned work' },
  doing: { name: 'doing', color: 'f0883e', description: 'Someone is working on it now' },
};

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
  const r = `/repos/${repo}`;
  return {
    call,
    createIssue: (title, body, labels) => call('POST', `${r}/issues`, { title, body, labels }),
    getIssue: (n) => call('GET', `${r}/issues/${n}`),
    updateIssue: (n, patch) => call('PATCH', `${r}/issues/${n}`, patch),
    comment: (n, body) => call('POST', `${r}/issues/${n}/comments`, { body }),
    addLabels: (n, labels) => call('POST', `${r}/issues/${n}/labels`, { labels }),
    addAssignees: (n, assignees) => call('POST', `${r}/issues/${n}/assignees`, { assignees }),
    // Pull requests also come back from the issues API; drop them.
    openIssues: async () =>
      (await call('GET', `${r}/issues?state=open&per_page=100`)).filter((i) => !i.pull_request),
    closedSince: async (sinceIso) =>
      (await call('GET', `${r}/issues?state=closed&per_page=50&sort=updated&since=${sinceIso}`))
        .filter((i) => !i.pull_request && i.state_reason !== 'not_planned' && i.closed_at >= sinceIso),
    recentCommits: (n = 5) => call('GET', `${r}/commits?per_page=${n}`),
  };
}
