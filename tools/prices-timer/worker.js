// Starts the "prices" workflow of SkyblockUltimate-Data on time. GitHub's own schedule starts it only 4 or 5 times a day.
// Set-up: docs/guides/marc-steps.md, section 8. The only secret is GITHUB_TOKEN, which is never logged.
export default {
  async scheduled(event, env) {
    const answer = await fetch(`https://api.github.com/repos/${env.DATA_REPO}/actions/workflows/prices.yml/dispatches`, {
      method: 'POST',
      headers: {
        authorization: `Bearer ${env.GITHUB_TOKEN}`,
        accept: 'application/vnd.github+json',
        'content-type': 'application/json',
        'user-agent': 'prices-timer',
      },
      body: JSON.stringify({ ref: 'main' }),
    });
    // A failed run shows up red in Cloudflare; the next one tries again. 401 or 403: the token ended or lacks "Actions".
    if (!answer.ok) throw new Error(`GitHub answered ${answer.status}`);
  },
};
