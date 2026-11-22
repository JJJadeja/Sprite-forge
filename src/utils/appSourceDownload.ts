export async function downloadAppSourceZip(): Promise<void> {
  const response = await fetch('/spriteforge-project.zip', { cache: 'no-store' });
  if (!response.ok) {
    throw new Error(`Unable to prepare ZIP archive (${response.status})`);
  }

  const blob = await response.blob();
  const objectUrl = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = objectUrl;
  link.download = 'spriteforge-project.zip';
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  window.setTimeout(() => URL.revokeObjectURL(objectUrl), 1500);
}
