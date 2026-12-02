import asyncio, json, os
from playwright.async_api import async_playwright
HTML = os.path.abspath("../../companion/vassal-vers-compagnon.html")
async def main():
    async with async_playwright() as p:
        b = await p.chromium.launch(executable_path="/usr/bin/google-chrome", args=["--no-sandbox"])
        errors = []
        for f in ["cryhavoc.vmod", "../test.vmod"]:
            page = await b.new_page(viewport={"width": 1280, "height": 900})
            page.on("pageerror", lambda e: errors.append(str(e)))
            await page.goto("file://" + HTML)
            await page.set_input_files("#file", f)
            await page.wait_for_selector("#result:not(.hidden)", timeout=5000)
            await page.wait_for_timeout(300)
            print("====", f)
            print(await page.inner_text("#json"))
            await page.screenshot(path=os.path.basename(f) + ".png", full_page=True)
            await page.close()
        print("erreurs JS :", errors or "aucune")
        await b.close()
asyncio.run(main())
