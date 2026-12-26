if (window.ScanHost)
  discordScan(
    document.querySelector("main"),
    (display, username) => ScanHost.applyNames(display, username),
    () => ScanHost.cancelScan(),
    true,
  );
