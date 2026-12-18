import { nothing } from 'lit';

// Only link to explicit web destinations or AEM content on the local Author.
export function previewUrl(value?: string) {
  if (!value) return nothing;
  try {
    if (value.startsWith('/content/') && !value.includes('\\')) {
      const url = new URL(value, window.location.protocol + '//' + window.location.hostname + ':4502');
      return url.pathname.startsWith('/content/') ? url.href : nothing;
    }
    const url = new URL(value);
    return ['http:', 'https:'].includes(url.protocol) ? url.href : nothing;
  } catch {
    return nothing;
  }
}
