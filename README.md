# MyMind Web

## Selenium tests

Start the app in test mode from the repository root:

```bat
iniciar-app.bat
```

In a second terminal, run the tests from `selenium-tests`:

```bat
cd selenium-tests
mvn test -Dmymind.headless=false
```

This opens Brave in a visible window. Brave is the default browser and the
default is visible (`mymind.headless=false`). Use `-Dmymind.headless=true`
to run without a window.

```bat
mvn test -Dmymind.browser=brave -Dmymind.headless=false
```

After running `mvn verify`, Maven creates an HTML test report at
`selenium-tests/target/reports/surefire.html`. It also captures a PNG screenshot
after every test in `selenium-tests/target/screenshots/`.

Brave is detected in its usual installation path. If it is installed elsewhere,
set `-Dmymind.browserBinary` to the full path of its executable. The selected
browser must be installed, and the app must remain running at
`http://localhost:5000` while the tests execute.
