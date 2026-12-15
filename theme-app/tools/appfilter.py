#!/usr/bin/env python3
"""Writes appfilter.xml (res/xml and assets) and drawable.xml from the map below.
Run from theme-app/:  python3 tools/appfilter.py
Activity names vary between One UI versions, so some apps list more than one."""
import os

MAP = [
    # Samsung (One UI)
    ("com.samsung.android.dialer/com.samsung.android.dialer.DialtactsActivity", "ember_phone"),
    ("com.samsung.android.app.contacts/com.samsung.android.contacts.contactslist.PeopleActivity", "ember_contacts"),
    ("com.samsung.android.messaging/com.android.mms.ui.ConversationComposer", "ember_messages"),
    ("com.sec.android.app.camera/com.sec.android.app.camera.Camera", "ember_camera"),
    ("com.sec.android.gallery3d/com.samsung.android.gallery.app.activity.GalleryActivity", "ember_gallery"),
    ("com.sec.android.gallery3d/com.sec.android.gallery3d.app.GalleryActivity", "ember_gallery"),
    ("com.android.settings/com.android.settings.Settings", "ember_settings"),
    ("com.samsung.android.calendar/com.samsung.android.app.calendar.activity.MainActivity", "ember_calendar"),
    ("com.sec.android.app.clockpackage/com.sec.android.app.clockpackage.ClockPackage", "ember_clock"),
    ("com.sec.android.app.popupcalculator/com.sec.android.app.popupcalculator.Calculator", "ember_calculator"),
    ("com.sec.android.app.myfiles/com.sec.android.app.myfiles.external.ui.MainActivity", "ember_files"),
    ("com.sec.android.app.myfiles/com.sec.android.app.myfiles.ui.MainActivity", "ember_files"),
    ("com.sec.android.app.sbrowser/com.sec.android.app.sbrowser.SBrowserMainActivity", "ember_browser"),
    ("com.sec.android.app.samsungapps/com.sec.android.app.samsungapps.SamsungAppsMainActivity", "ember_store"),
    ("com.samsung.android.app.notes/com.samsung.android.app.notes.memolist.MemoListActivity", "ember_notes"),
    ("com.samsung.android.app.notes/com.samsung.android.app.notes.main.MainActivity", "ember_notes"),
    ("com.sec.android.app.voicenote/com.sec.android.app.voicenote.main.VNMainActivity", "ember_recorder"),
    ("com.sec.android.daemonapp/com.sec.android.daemonapp.app.MainActivity", "ember_weather"),
    ("com.sec.android.app.shealth/com.samsung.android.app.shealth.home.HomeDashboardActivity", "ember_health"),
    ("com.sec.android.app.shealth/com.samsung.android.app.shealth.home.HomeMainActivity", "ember_health"),
    ("com.samsung.android.spay/com.samsung.android.spay.ui.SpayMainActivity", "ember_wallet"),
    ("com.samsung.android.spay/com.samsung.android.spay.ui.SpayLauncherActivity", "ember_wallet"),
    ("com.samsung.android.oneconnect/com.samsung.android.oneconnect.ui.SCMainActivity", "ember_home"),
    ("com.samsung.android.oneconnect/com.samsung.android.oneconnect.ui.MainActivity", "ember_home"),
    ("com.samsung.android.app.watchmanager/com.samsung.android.app.watchmanager.setupwizard.SetupWizardWelcomeActivity", "ember_wearable"),
    ("com.samsung.android.email.provider/com.samsung.android.email.ui.messageview.MessageFolderActivity", "ember_email"),
    ("com.samsung.android.email.provider/com.samsung.android.email.ui.activity.MessageListXL", "ember_email"),
    ("com.samsung.android.app.reminder/com.samsung.android.app.reminder.ui.LaunchMainActivity", "ember_check"),
    ("com.samsung.android.voc/com.samsung.android.voc.LauncherActivity", "ember_star"),
    ("com.samsung.android.game.gamehome/com.samsung.android.game.gamehome.main.MainActivity", "ember_gamepad"),
    ("com.samsung.android.game.gamehome/com.samsung.android.game.gamehome.app.MainActivity", "ember_gamepad"),
    ("com.samsung.android.app.tips/com.samsung.android.app.tips.TipsMainActivity", "ember_tips"),
    ("com.sec.android.easyMover/com.sec.android.easyMover.Launcher", "ember_swap"),
    ("com.sec.android.easyMover/com.sec.android.easyMover.ui.launch.LauncherActivity", "ember_swap"),
    ("com.samsung.android.app.find/com.samsung.android.app.find.MainActivity", "ember_maps"),
    ("com.samsung.android.bixby.agent/com.samsung.android.bixby.assistanthome.AssistantHomeLauncherActivity", "ember_spark"),
    ("com.samsung.android.scloud/com.samsung.android.scloud.app.ui.splash.launcher", "ember_drive"),
    ("com.samsung.android.forest/com.samsung.android.forest.launcher.LauncherActivity", "ember_shield"),
    ("com.samsung.android.app.spage/com.samsung.android.app.spage.main.LauncherActivity", "ember_star"),
    ("com.samsung.android.app.sketchbook/com.samsung.android.app.sketchbook.application.DrawingActivity", "ember_notes"),
    ("com.samsung.android.goodlock/com.samsung.android.goodlock.GoodLockActivity", "ember_lock"),
    ("com.samsung.android.goodlock/com.samsung.android.goodlock.MainActivity", "ember_lock"),
    ("com.samsung.android.video/com.samsung.android.video.list.activity.VideoList", "ember_video"),
    ("com.samsung.android.app.galaxyfinder/com.samsung.android.app.galaxyfinder.GalaxyFinderActivity", "ember_search"),
    ("com.samsung.android.lool/com.samsung.android.sm.ui.dashboard.SmartManagerDashBoardActivity", "ember_shield"),
    ("com.samsung.android.app.updatecenter/com.samsung.android.app.updatecenter.activity.MainActivity", "ember_download"),
    # Google
    ("com.android.chrome/com.google.android.apps.chrome.Main", "ember_compass"),
    ("com.google.android.youtube/com.google.android.youtube.app.honeycomb.Shell$HomeActivity", "ember_youtube"),
    ("com.google.android.youtube/com.google.android.youtube.HomeActivity", "ember_youtube"),
    ("com.google.android.gm/com.google.android.gm.ConversationListActivityGmail", "ember_mail_red"),
    ("com.google.android.apps.maps/com.google.android.maps.MapsActivity", "ember_maps"),
    ("com.android.vending/com.android.vending.AssetBrowserActivity", "ember_play"),
    ("com.google.android.googlequicksearchbox/com.google.android.googlequicksearchbox.SearchActivity", "ember_search"),
    ("com.google.android.apps.photos/com.google.android.apps.photos.home.HomeActivity", "ember_photos"),
    ("com.google.android.apps.docs/com.google.android.apps.docs.app.NewMainProxyActivity", "ember_drive"),
    ("com.google.android.apps.youtube.music/com.google.android.apps.youtube.music.activities.MusicActivity", "ember_music"),
    ("com.google.android.apps.messaging/com.google.android.apps.messaging.ui.ConversationListActivity", "ember_chat_blue"),
    ("com.google.android.dialer/com.google.android.dialer.extensions.GoogleDialtactsActivity", "ember_phone_blue"),
    ("com.google.android.calendar/com.android.calendar.AllInOneActivity", "ember_calendar_blue"),
    ("com.google.android.keep/com.google.android.keep.activities.BrowseActivity", "ember_bulb"),
    ("com.google.android.apps.translate/com.google.android.apps.translate.TranslateActivity", "ember_translate"),
    ("com.google.android.apps.tachyon/com.google.android.apps.tachyon.MainActivity", "ember_videocall"),
    ("com.google.android.apps.meetings/com.google.android.apps.meetings.MainActivity", "ember_videocall"),
    # Popular apps
    ("com.whatsapp/com.whatsapp.Main", "ember_chat_green"),
    ("com.whatsapp.w4b/com.whatsapp.Main", "ember_chat_green"),
    ("com.facebook.katana/com.facebook.katana.LoginActivity", "ember_people"),
    ("com.facebook.orca/com.facebook.orca.auth.StartScreenActivity", "ember_spark"),
    ("com.instagram.android/com.instagram.mainactivity.LauncherActivity", "ember_insta"),
    ("com.instagram.android/com.instagram.android.activity.MainTabActivity", "ember_insta"),
    ("com.viber.voip/com.viber.voip.WelcomeActivity", "ember_phone_violet"),
    ("org.telegram.messenger/org.telegram.ui.LaunchActivity", "ember_plane"),
    ("org.telegram.messenger.web/org.telegram.ui.LaunchActivity", "ember_plane"),
    ("com.zhiliaoapp.musically/com.ss.android.ugc.aweme.splash.SplashActivity", "ember_note_dark"),
    ("com.ss.android.ugc.trill/com.ss.android.ugc.aweme.splash.SplashActivity", "ember_note_dark"),
    ("com.spotify.music/com.spotify.music.MainActivity", "ember_equalizer"),
    ("com.netflix.mediaclient/com.netflix.mediaclient.ui.launch.UIWebViewActivity", "ember_tv"),
    ("us.zoom.videomeetings/com.zipow.videobox.LauncherActivity", "ember_videocall"),
    ("com.microsoft.teams/com.microsoft.skype.teams.views.activities.SplashActivity", "ember_videocall"),
    ("com.microsoft.office.outlook/com.microsoft.office.outlook.MainActivity", "ember_email"),
    ("com.imo.android.imoim/com.imo.android.imoim.activities.Home", "ember_chat_blue"),
    ("com.google.android.apps.nbu.files/com.google.android.apps.nbu.files.home.HomeActivity", "ember_files"),
    ("com.google.android.apps.adm/com.google.android.apps.adm.activities.MainActivity", "ember_maps"),
    ("com.google.android.apps.authenticator2/com.google.android.apps.authenticator2.main.MainActivity", "ember_lock"),
    ("com.google.android.apps.bard/com.google.android.apps.bard.shellapp.BardEntryPointActivity", "ember_ai_sunset"),
    ("com.google.android.apps.chromecast.app/com.google.android.apps.chromecast.app.DiscoveryActivity", "ember_home"),
    ("com.google.android.apps.docs.editors.sheets/com.google.android.apps.docs.app.NewMainProxyActivity", "ember_calculator"),
    ("com.google.android.apps.walletnfcrel/com.google.commerce.tapandpay.android.wallet.WalletActivity", "ember_wallet"),
    ("com.google.android.apps.youtube.creator/com.google.android.apps.youtube.creator.main.MainActivity", "ember_video"),
    ("com.google.android.videos/com.google.android.videos.GoogleTvEntryPoint", "ember_tv"),
    # AI assistants
    ("com.openai.chatgpt/com.openai.chatgpt.MainActivity", "ember_ai_graphite"),
    ("com.anthropic.claude/com.anthropic.claude.mainactivity.MainActivity", "ember_ai_coral"),
    ("ai.perplexity.app.android/ai.perplexity.app.android.ui.main.MainActivity", "ember_ai_teal"),
    ("ai.x.grok/ai.x.grok.main.GrokActivity", "ember_ai_white"),
    ("com.deepseek.chat.nov/com.deepseek.chat.MainActivity", "ember_ai_blue"),
    ("com.moonshot.kimichat/com.moonshot.kimichat.MainActivity", "ember_ai_indigo"),
    # Shopping, travel, tools
    ("com.amazon.mShop.android.shopping/com.amazon.mShop.home.HomeActivity", "ember_bag_orange"),
    ("com.alibaba.aliexpresshd/com.aliexpress.app.FirstActivity", "ember_bag_red"),
    ("com.alibaba.intl.android.apps.poseidon/com.alibaba.intl.android.apps.poseidon.app.activity.ActivityMainMaterial", "ember_bag_orange"),
    ("com.ebay.mobile/com.ebay.mobile.home.impl.main.MainActivity", "ember_bag_blue"),
    ("com.einnovation.temu/com.baogong.splash.activity.MainFrameActivity", "ember_bag_orange"),
    ("com.daraz.android/com.lazada.activities.EnterActivity", "ember_bag_red"),
    ("com.justeat.app.uk/com.jet.singleactivity.ui.MainActivity", "ember_bag_orange"),
    ("com.ubercab/com.ubercab.presidio.app.core.root.RootActivity", "ember_car"),
    ("com.brave.browser/com.google.android.apps.chrome.Main", "ember_compass_orange"),
    ("com.duckduckgo.mobile.android/com.duckduckgo.app.launch.Launcher", "ember_search"),
    ("com.microsoft.skydrive/com.microsoft.skydrive.MainActivity", "ember_drive"),
    ("com.github.android/com.github.android.main.MainActivity", "ember_code"),
    ("com.termux/com.termux.app.TermuxActivity", "ember_terminal"),
    ("com.intsig.camscanner/com.intsig.camscanner.mainmenu.mainactivity.MainActivity", "ember_notes"),
    ("com.dv.adm/com.dv.get.Main", "ember_download"),
    ("org.videolan.vlc/org.videolan.vlc.StartActivity", "ember_play"),
    ("com.lagradost.cloudstream3/com.lagradost.cloudstream3.ui.account.AccountSelectActivity2", "ember_play"),
    ("com.kick.mobile/com.kick.mobile.MainActivity", "ember_video"),
    ("com.facebook.lite/com.facebook.lite.MainActivity", "ember_people"),
    ("com.huami.watch.hmwatchmanager/com.xiaomi.hm.health.activity.StartUpActivity", "ember_wearable"),
    ("com.lgeha.nuts/com.lgeha.nuts.MainActivity", "ember_home"),
    ("com.tplink.iot/com.tplink.iot.view.welcome.StartupActivity", "ember_home"),
    ("com.tplink.tether/com.tplink.tether.WelcomeActivity", "ember_wifi"),
    ("com.tplink.vigi/com.tplink.ipc.ui.main.AppBootActivity", "ember_videocall"),
    ("com.travelesimapp/com.travelesimapp.MainActivity", "ember_plane"),
    ("com.yablio.sendfilestotv/com.yablio.sendfilestotv.ui.MainActivity", "ember_tv"),
    ("com.strigern.airdrop/com.strigern.airdrop.MainActivity", "ember_swap"),
    ("com.mic.diagnostics/com.mic.diagnostics.MainActivity", "ember_shield"),
    ("com.digilocker.android/in.gov.digilocker.views.mainactivity.SplashScreenActivity", "ember_files"),
    ("uk.gov.hmrc.ptcalc/uk.gov.hmrc.ptcalc.presentation.splash.SplashActivity", "ember_calculator"),
    ("com.amazon.dee.app/com.amazon.dee.app.icon_alias.ClassicIconAlias", "ember_messages"),
    ("com.stagecoach.stagecoachbus/com.stagecoach.stagecoachbus.views.splash.SplashScreenActivity", "ember_car"),
    ("com.samsung.android.gallery.assistant.app/com.samsung.android.gallery.assistant.app.activity.launcher.LauncherActivity", "ember_gallery"),
    ("com.moneysupermarket.phoenix/com.moneysupermarket.phoenix.SplashActivity", "ember_check"),
    # Money (UK and Nepal)
    ("com.paypal.android.p2pmobile/com.paypal.oslo.app.MainActivity", "ember_wallet"),
    ("com.revolut.revolut/com.revolut.ui.login.pin.LoginActivity", "ember_wallet"),
    ("co.uk.getmondo/co.uk.getmondo.splash.SplashActivity", "ember_wallet"),
    ("com.myklarnamobile/com.klarna.LaunchActivity", "ember_wallet"),
    ("com.affirm.central/com.affirm.central.BrowserLauncherActivity", "ember_wallet"),
    ("com.barclays.android.barclaysmobilebanking/com.barclays.android.registration.TbaSplashActivity", "ember_bank_blue"),
    ("com.grppl.android.shell.CMBlloydsTSB73/com.halifax.halifax.GrappleActivity", "ember_bank_blue"),
    ("uk.co.hsbc.hsbcukmobilebanking/com.hsbc.mobilebanking.splash.SplashActivity", "ember_bank"),
    ("com.mns.mnsuk.android/com.hsbc.mobilebanking.splash.SplashActivity", "ember_bank"),
    ("com.zopa.zeos/com.zopa.zeos.MainActivity", "ember_bank"),
    ("com.vanquis.app/com.vanquis.app.ui.MainActivity", "ember_bank_blue"),
    ("com.novuna.personalfinance/com.novuna.personalfinance.MainActivity", "ember_bank"),
    ("com.moneyboxapp/com.moneyboxapp.app.REGULAR", "ember_bank_blue"),
    ("com.creditkarma.mobile.international/com.creditkarma.mobile.international.landing.ui.LandingActivity", "ember_check"),
    ("net.intellectsoft.experian/uk.co.experian.mobile.MainActivity", "ember_check"),
    ("com.remitly.androidapp/com.remitly.androidapp.MainActivity", "ember_swap"),
    ("com.worldremit.android/com.worldremit.xt.android.MainActivity", "ember_swap"),
    ("com.f1soft.esewa/com.f1soft.esewa.activity.splash.ui.SplashScreenActivity", "ember_wallet_green"),
    ("com.khalti/com.khalti.MainActivity", "ember_wallet"),
    ("com.paynep.moru/com.paynep.moru.MainActivity", "ember_swap"),
    ("com.f1soft.nabilmbank/com.f1soft.nabilmbank.MainActivity", "ember_bank_blue"),
    ("com.himalayanbank.himbplus/com.himalayanbank.himbplus.OnlineBanking", "ember_bank"),
    ("com.swifttechnology.globalsmart/com.swifttechnology.globalsmart.launcher.DefaultLauncherAlias", "ember_bank"),
    ("com.infodev.nchl_android/com.infodev.nchl_android.ui.splash.mvp.SplashActivity", "ember_bank_blue"),
    # Nepal
    ("com.hamropatro/com.hamropatro.MainActivity", "ember_calendar_np"),
    ("np.com.nepalipatro/np.com.nepalipatro.MainActivity", "ember_calendar_np"),
    ("com.santosh.nepalcalendar/com.santosh.nepalcalendar.MainActivity", "ember_calendar_np"),
    ("com.alokmandavgane.hinducalendar/com.alokmandavgane.hinducalendar.MainActivity", "ember_calendar"),
    ("com.app.kreon.hinducalendar/com.arun.calendar.MainActivity", "ember_calendar"),
    ("com.radoxo.np/com.radoxo.radio.MainActivity", "ember_radio"),
    ("np.com.nettv/np.com.nettv.MainActivity", "ember_tv"),
    ("com.mventus.ncell.activity/com.mventus.ncell.activity.MainActivity", "ember_phone_violet"),
    ("com.nepalelectricityauthority.nea/com.nepalelectricityauthority.nea.MainActivity", "ember_bolt"),
    ("com.yajtech.nagarikapp/com.yajtech.nagarikapp.MainActivity", "ember_shield"),
    ("np.gov.ssf/np.gov.ssf.MainActivity", "ember_shield"),
    # Santosh's own apps
    ("np.com.santoshkumaradhikari.radio/np.com.santoshkumaradhikari.radio.MainActivity", "ember_radio"),
    ("np.com.santoshkumaradhikari.stream/np.stream.WelcomeActivity", "ember_stream"),
    ("np.com.santoshkumaradhikari.browser/np.com.santoshkumaradhikari.browser.BrowserActivity", "ember_browser"),
    ("np.com.santoshkumaradhikari.browser.gecko/np.com.santoshkumaradhikari.browser.gecko.GeckoBrowserActivity", "ember_browser"),
    ("np.com.santoshkumaradhikari.battery/np.com.santoshkumaradhikari.battery.MainActivity", "ember_battery"),
    ("np.com.santoshkumaradhikari.budbridge/np.com.santoshkumaradhikari.budbridge.MainActivity", "ember_earbuds"),
]

EXTRA = ["ember_radio", "ember_calendar_np", "ember_stream", "ember_bank", "ember_lock"]  # shown for manual picks


def main():
    used = []
    for _, d in MAP:
        if d not in used:
            used.append(d)
    for d in EXTRA:
        if d not in used:
            used.append(d)
    for d in used:
        assert os.path.exists(f"app/src/main/res/drawable-nodpi/{d}.png"), d
    lines = ['<?xml version="1.0" encoding="utf-8"?>', "<resources>",
             '    <iconback img1="ember_iconback" />',
             '    <iconmask img1="ember_iconmask" />',
             '    <scale factor="0.72" />']
    for comp, d in MAP:
        comp = comp.replace("$", "$")
        lines.append(f'    <item component="ComponentInfo{{{comp}}}" drawable="{d}" />')
    lines.append("</resources>")
    xml = "\n".join(lines) + "\n"
    os.makedirs("app/src/main/res/xml", exist_ok=True)
    os.makedirs("app/src/main/assets", exist_ok=True)
    for p in ("app/src/main/res/xml/appfilter.xml", "app/src/main/assets/appfilter.xml"):
        open(p, "w").write(xml)
    dl = ['<?xml version="1.0" encoding="utf-8"?>', "<resources>", '    <version>1</version>', '    <category title="All" />']
    dl += [f'    <item drawable="{d}" />' for d in used]
    dl.append("</resources>")
    body = "\n".join(dl) + "\n"
    open("app/src/main/res/xml/drawable.xml", "w").write(body)
    open("app/src/main/assets/drawable.xml", "w").write(body)
    print(len(MAP), "components,", len(used), "drawables")


main()
