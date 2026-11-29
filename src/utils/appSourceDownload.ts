async function triggerZipDownload(endpoint: string, filename: string): Promise<void> {
  const response = await fetch(endpoint, { cache: 'no-store' });
  if (!response.ok) {
    throw new Error(`Unable to prepare ZIP archive (${response.status})`);
  }

  const blob = await response.blob();
  const objectUrl = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = objectUrl;
  link.download = filename;
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  window.setTimeout(() => URL.revokeObjectURL(objectUrl), 1500);
}

export async function downloadAppSourceZip(): Promise<void> {
  await triggerZipDownload('/spriteforge-project.zip', 'spriteforge-project.zip');
}

export async function downloadNativeAndroidZip(): Promise<void> {
  await triggerZipDownload('/spriteforge-android-native.zip', 'spriteforge-android-native.zip');
}
