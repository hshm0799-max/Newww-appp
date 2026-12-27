const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_blr_123";
const BOB_UID = "bob_che_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, now) {
  return {
    userId: uid,
    displayName: "Aarav Sharma",
    city: "Bengaluru",
    locality: "Indiranagar",
    householdMembers: 4,
    dailyGoalLiters: 440,
    meterMode: "MANUAL_LOG",
    totalLitersUsed: 0,
    totalLitersSaved: 0,
    streakDays: 0,
    activeLeaksCount: 0,
    createdAt: now,
    updatedAt: now,
  };
}

function validWaterLog(uid, now) {
  return {
    userId: uid,
    category: "BATHROOM",
    liters: 45,
    flowRateLpm: 8.5,
    note: "Morning bucket bath",
    dayKey: "2026-12-27",
    source: "QUICK_TAP",
    createdAt: now,
    updatedAt: now,
  };
}

function validAlert(uid, now) {
  return {
    userId: uid,
    title: "Overnight continuous flow detected",
    location: "Overhead Tank",
    severity: "HIGH",
    estimatedLossLph: 22,
    status: "OPEN",
    detectionReason: "132 L drop recorded between 11 PM and 5 AM.",
    createdAt: now,
    updatedAt: now,
  };
}

function validLeaderboard(uid, now) {
  return {
    userId: uid,
    visibility: "PUBLIC",
    displayName: "Aarav Sharma",
    city: "Bengaluru",
    locality: "Indiranagar",
    householdMembers: 4,
    monthlySavingsLiters: 2450,
    efficiencyPct: 78,
    streakDays: 6,
    badgeTier: "GUARDIAN",
    createdAt: now,
    updatedAt: now,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, now)));
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("water_logs").get());
  await assertFails(unauth.collection("leaderboard").where("visibility", "==", "PUBLIC").get());
});

test("UserProfile: owner CRUD succeeds, cross-user and ghost fields fail", async () => {
  const now = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, now)));

  // Reject ghost/extra field on fresh doc create
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).set({
      ...validProfile(BOB_UID, now),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      ...validProfile(BOB_UID, now),
      id: BOB_UID,
    })
  );

  // Reject future timestamp
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).set({
      ...validProfile(BOB_UID, new Date(Date.now() + 60000)),
    })
  );

  // Partial update allowed for owner
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      dailyGoalLiters: 400,
      city: "Chennai",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable createdAt cannot be altered
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user read & update denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ city: "Delhi" }));
});

test("WaterLog: owner create, query, update, and cross-user isolation", async () => {
  const now = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("water_logs").doc("log_1").set(validWaterLog(ALICE_UID, now))
  );

  // Empty optional fields omitted
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("water_logs").doc("log_2").set({
      userId: ALICE_UID,
      category: "KITCHEN",
      liters: 18,
      dayKey: "2026-12-27",
      source: "MANUAL",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Invalid dayKey rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("water_logs").doc("log_bad").set({
      ...validWaterLog(ALICE_UID, now),
      dayKey: "27-12-2026",
    })
  );

  // Owner list succeeds even without secondary filter
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("water_logs").get()
  );

  // Cross-user list and get fail
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("water_logs").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("water_logs").doc("log_1").get()
  );
});

test("LeakAlert: terminal state locking prevents reopening resolved alerts", async () => {
  const now = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("leak_alerts").doc("alert_1").set(validAlert(ALICE_UID, now))
  );

  // Cannot create directly as RESOLVED
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("leak_alerts").doc("alert_2").set({
      ...validAlert(ALICE_UID, now),
      status: "RESOLVED",
    })
  );

  // Resolve OPEN alert
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("leak_alerts").doc("alert_1").update({
      status: "RESOLVED",
      resolvedAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock: cannot reopen RESOLVED alert
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("leak_alerts").doc("alert_1").update({
      status: "OPEN",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Leaderboard: public filtered list succeeds, unfiltered list and cross-user write fail", async () => {
  const now = new Date(Date.now() - 5000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Regression: owner must be able to get() their own non-existent doc before first sync
  await assertSucceeds(aliceDb.collection("leaderboard").doc(ALICE_UID).get());
  // Non-owner cannot probe a non-existent leaderboard doc
  await assertFails(bobDb.collection("leaderboard").doc(ALICE_UID).get());

  await assertSucceeds(
    aliceDb.collection("leaderboard").doc(ALICE_UID).set(validLeaderboard(ALICE_UID, now))
  );

  // Signed-in user can read existing PUBLIC doc and filtered public leaderboard
  await assertSucceeds(bobDb.collection("leaderboard").doc(ALICE_UID).get());
  await assertSucceeds(
    bobDb.collection("leaderboard").where("visibility", "==", "PUBLIC").get()
  );

  // Unfiltered query rejected (rules are not filters)
  await assertFails(bobDb.collection("leaderboard").get());

  // Cross-user write rejected
  await assertFails(
    bobDb.collection("leaderboard").doc(ALICE_UID).update({
      monthlySavingsLiters: 99999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject PII ghost field (email) on create
  await assertFails(
    bobDb.collection("leaderboard").doc(BOB_UID).set({
      ...validLeaderboard(BOB_UID, now),
      email: "bob@example.com",
    })
  );
});

test("ViralKit: owner create, list, delete succeed; cross-user and invalid score fail", async () => {
  const now = new Date(Date.now() - 4000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const kitPayload = {
    userId: ALICE_UID,
    videoName: "reel_water_hack.mp4",
    language: "Hinglish",
    viralTopic: "RO waste water reuse hack",
    viralScore: 88,
    contentSummary: "Short home demo reusing RO drain water for plants.",
    ytTitle: "RO Waste Water Se Lakhon Liters Bachao!",
    ytAltTitle: "Stop Throwing RO Water Away — Try This!",
    ytHook: "Har roz aap 30 liter paani naali mein baha rahe hain!",
    ytDescription: "Quick Indian home hack to reuse RO reject water.",
    ytHashtags: "#WaterSaving #India #Shorts #EcoHack",
    ytBestTime: "7:00 PM - 9:00 PM IST",
    ytStrategy: "Pin a comment asking viewers how they reuse RO water.",
    igHook: "Wait! Stop pouring RO drain water away!",
    igCaption: "Save 25L daily with this 10-second setup. Save this reel!",
    igHashtags: "#ReelsIndia #SaveWater #HomeHacks",
    igCoverTip: "Bold text: 25L Saved Daily!",
    igBestTime: "6:30 PM - 8:30 PM IST",
    igStrategy: "Keep loop tight under 18 seconds for replay boost.",
    fbHeadline: "Simple Trick to Reuse RO Reject Water at Home",
    fbPost: "Every Indian home should try this easy setup. Share with family!",
    fbHashtags: "#SaveWaterIndia #SmartHome",
    fbBestTime: "8:00 PM - 9:30 PM IST",
    fbStrategy: "Post natively in local apartment community groups.",
    growthChecklist: "• Use 9:16 vertical crop\n• Add crisp subtitles",
    createdAt: now,
    updatedAt: now,
  };

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("viral_kits").doc("kit_1").set(kitPayload)
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("viral_kits").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("viral_kits").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("viral_kits").doc("kit_bad").set({
      ...kitPayload,
      viralScore: 150,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("viral_kits").doc("kit_1").delete()
  );
});

test("Hotel & Restaurant collections: owner CRUD succeeds, cross-user and invalid payloads fail", async () => {
  const now = new Date(Date.now() - 4000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceRef = aliceDb.collection("users").doc(ALICE_UID);

  // 1. hotel_units
  const unitData = {
    userId: ALICE_UID,
    unitType: "ROOM",
    code: "R-101",
    name: "Deluxe Suite 101",
    status: "READY",
    waterLitersToday: 180,
    coversOrGuests: 2,
    note: "Aerator installed",
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(aliceRef.collection("hotel_units").doc("u1").set(unitData));
  await assertSucceeds(
    aliceRef.collection("hotel_units").doc("u1").update({
      status: "OCCUPIED",
      waterLitersToday: 260,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("hotel_units").get());
  await assertFails(aliceRef.collection("hotel_units").doc("u_bad").set({ ...unitData, status: "BROKEN" }));

  // 2. hotel_checklists
  const taskData = {
    userId: ALICE_UID,
    dept: "KITCHEN",
    title: "Clean grease trap before lunch rush",
    shift: "MORNING",
    isDone: false,
    dayKey: "2026-12-27",
    assignee: "Chef Arjun",
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(aliceRef.collection("hotel_checklists").doc("t1").set(taskData));
  await assertSucceeds(
    aliceRef.collection("hotel_checklists").doc("t1").update({
      isDone: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("hotel_checklists").get());

  // 3. hotel_expenses
  const expData = {
    userId: ALICE_UID,
    category: "WATER_TANKER",
    vendor: "Cauvery Tankers",
    amountInr: 1200,
    gstPct: 5,
    quantityNote: "10,000 L Tanker",
    dayKey: "2026-12-27",
    isPaid: false,
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(aliceRef.collection("hotel_expenses").doc("e1").set(expData));
  await assertSucceeds(
    aliceRef.collection("hotel_expenses").doc("e1").update({
      isPaid: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(aliceRef.collection("hotel_expenses").doc("e_bad").set({ ...expData, gstPct: 50 }));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("hotel_expenses").get());

  // 4. hotel_tickets
  const ticketData = {
    userId: ALICE_UID,
    ticketType: "PLUMBING",
    dept: "WATER_UTILITY",
    title: "Kitchen sink tap dripping",
    description: "Slow drip wasting approx 10 L/hr.",
    location: "Main Kitchen",
    severity: "HIGH",
    status: "OPEN",
    rating: 4,
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(aliceRef.collection("hotel_tickets").doc("tk1").set(ticketData));
  await assertSucceeds(
    aliceRef.collection("hotel_tickets").doc("tk1").update({
      status: "RESOLVED",
      resolvedAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("hotel_tickets").get());
  await assertFails(aliceRef.collection("hotel_tickets").doc("tk_bad").set({ ...ticketData, rating: 7 }));

  // 5. hotel_ai_plans
  const planData = {
    userId: ALICE_UID,
    problemSummary: "High monthly water tanker bill",
    language: "Hinglish",
    rootCause: "Unregulated pre-rinse spray and overhead float overflow.",
    urgency: "HIGH",
    monthlySavingsInr: 18500,
    waterImpactLiters: 42000,
    immediateSteps: "1. Fit aerators on all kitchen taps\n2. Inspect rooftop float valve",
    staffSop: "Log morning and closing tank meter readings daily.",
    preventionTips: "Run weekly cistern dye check on guest floors.",
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(aliceRef.collection("hotel_ai_plans").doc("p1").set(planData));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("hotel_ai_plans").get());
  await assertSucceeds(aliceRef.collection("hotel_ai_plans").doc("p1").delete());
});

test("DigitalMenu: owner create, update, list, delete succeed; cross-user and invalid price fail", async () => {
  const now = new Date(Date.now() - 4000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const menuRef = aliceDb.collection("users").doc(ALICE_UID).collection("menu_items");

  const itemData = {
    userId: ALICE_UID,
    name: "Paneer Tikka Masala",
    category: "MAIN_COURSE",
    priceInr: 280,
    dietary: "VEG",
    description: "Char-grilled cottage cheese in rich spiced tomato gravy.",
    spiceLevel: "MEDIUM",
    isBestseller: true,
    isAvailable: true,
    waterTag: "Eco Kitchen",
    createdAt: now,
    updatedAt: now,
  };

  await assertSucceeds(menuRef.doc("m1").set(itemData));
  await assertSucceeds(
    menuRef.doc("m1").update({
      isAvailable: false,
      priceInr: 295,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(menuRef.get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("menu_items").get());
  await assertFails(menuRef.doc("m_bad").set({ ...itemData, priceInr: 0 }));
  await assertFails(menuRef.doc("m_bad2").set({ ...itemData, dietary: "UNKNOWN" }));
  await assertSucceeds(menuRef.doc("m1").delete());
});

test("Reels, Reward Wallet, Transactions & Bookings: owner CRUD and invariants enforced", async () => {
  const now = new Date(Date.now() - 4000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceRef = aliceDb.collection("users").doc(ALICE_UID);

  // Reel
  const reelData = {
    userId: ALICE_UID,
    title: "Save water in hotel kitchen",
    caption: "Using aerators cut our kitchen bill by 30%!",
    category: "WATER_SAVING",
    hashtags: "#JalRaksha #SaveWater #EcoHotel",
    durationSec: 25,
    videoName: "kitchen_reel.mp4",
    pointsEarned: 100,
    dayKey: "2026-12-27",
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(aliceRef.collection("reels").doc("r1").set(reelData));
  await assertFails(aliceRef.collection("reels").doc("r1").update({ pointsEarned: 500 }));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("reels").get());

  // Wallet
  const walletData = {
    userId: ALICE_UID,
    balancePoints: 100,
    totalEarned: 100,
    totalRedeemed: 0,
    reelsCount: 1,
    updatedAt: now,
  };
  await assertSucceeds(aliceRef.collection("reward_wallet").doc("summary").set(walletData));
  await assertFails(aliceRef.collection("reward_wallet").doc("other").set(walletData));
  await assertSucceeds(
    aliceRef.collection("reward_wallet").doc("summary").update({
      balancePoints: 20,
      totalRedeemed: 80,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceRef.collection("reward_wallet").doc("summary").update({
      balancePoints: -10,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Immutable point transaction
  const txData = {
    userId: ALICE_UID,
    txType: "EARN_REEL",
    points: 100,
    title: "Reel Published: Save water in hotel kitchen",
    rupeeValue: 50,
    dayKey: "2026-12-27",
    createdAt: now,
  };
  await assertSucceeds(aliceRef.collection("point_transactions").doc("tx1").set(txData));
  await assertFails(aliceRef.collection("point_transactions").doc("tx1").update({ points: 999 }));
  await assertFails(aliceRef.collection("point_transactions").doc("tx1").delete());

  // Booking + cancel state lock
  const bookingData = {
    userId: ALICE_UID,
    bookingType: "HOTEL_ROOM",
    itemName: "Deluxe Suite 101",
    guestName: "Aarav",
    dateKey: "2026-12-28",
    timeSlot: "2:00 PM Check-in",
    guestsOrNights: 1,
    baseAmountInr: 2500,
    pointsUsed: 80,
    discountInr: 40,
    gstInr: 295,
    finalAmountInr: 2755,
    status: "CONFIRMED",
    bookingCode: "JR-4821",
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(aliceRef.collection("bookings").doc("b1").set(bookingData));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("bookings").get());
  await assertSucceeds(
    aliceRef.collection("bookings").doc("b1").update({
      status: "CANCELLED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceRef.collection("bookings").doc("b1").update({
      status: "CONFIRMED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("JalTube: videos, comments, interactions, subscriptions & playlists work with strict guards", async () => {
  const now = new Date(Date.now() - 4000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauth = testEnv.unauthenticatedContext().firestore();

  const videoData = {
    ownerId: ALICE_UID,
    visibility: "PUBLIC",
    channelId: ALICE_UID,
    channelName: "JalRaksha Official",
    title: "How to save 500L daily in Indian kitchen",
    description: "Practical aerator & RO reuse guide for homes and restaurants.",
    category: "WATER_SAVING",
    tags: "#SaveWater #India #EcoKitchen",
    durationSec: 185,
    isShort: false,
    thumbnailKey: "thumb_ro",
    viewsCount: 0,
    likesCount: 0,
    dislikesCount: 0,
    commentsCount: 0,
    createdAt: now,
    updatedAt: now,
  };

  // Unauth blocked
  await assertFails(unauth.collection("videos").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauth.collection("videos").doc("v1").set(videoData));

  // Owner creates valid video
  await assertSucceeds(aliceDb.collection("videos").doc("v1").set(videoData));
  await assertSucceeds(bobDb.collection("videos").where("visibility", "==", "PUBLIC").get());
  await assertFails(bobDb.collection("videos").get()); // unfiltered denied

  // Bob increments views/likes by +1 (allowed viewer interaction)
  await assertSucceeds(
    bobDb.collection("videos").doc("v1").update({
      viewsCount: 1,
      likesCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner edits metadata
  await assertSucceeds(
    aliceDb.collection("videos").doc("v1").update({
      title: "Updated: Save 500L daily in Indian kitchen",
      updatedAt: new Date(Date.now() - 900),
    })
  );

  // Comments: Bob creates, cannot edit, Alice cannot delete Bob's comment, Bob can delete own
  const commentData = {
    authorId: BOB_UID,
    authorName: "Bob Chennai",
    text: "Super helpful tip! Installed aerators today.",
    likesCount: 0,
    createdAt: new Date(Date.now() - 800),
  };
  await assertSucceeds(bobDb.collection("videos").doc("v1").collection("comments").doc("c1").set(commentData));
  await assertSucceeds(bobDb.collection("videos").doc("v1").collection("comments").get());
  await assertFails(bobDb.collection("videos").doc("v1").collection("comments").doc("c1").update({ text: "Edited" }));
  await assertFails(aliceDb.collection("videos").doc("v1").collection("comments").doc("c1").delete());
  await assertSucceeds(bobDb.collection("videos").doc("v1").collection("comments").doc("c1").delete());

  // User video_interactions (like, watch later, watch history)
  const interactionData = {
    userId: BOB_UID,
    videoId: "v1",
    reaction: "LIKE",
    savedWatchLater: true,
    watchProgressSec: 45,
    videoTitle: "How to save 500L daily in Indian kitchen",
    channelName: "JalRaksha Official",
    isShort: false,
    updatedAt: new Date(Date.now() - 700),
  };
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("video_interactions").doc("v1").set(interactionData)
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("video_interactions").doc("v1").get()
  );

  // Subscriptions
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("subscriptions").doc(ALICE_UID).set({
      userId: BOB_UID,
      channelId: ALICE_UID,
      channelName: "JalRaksha Official",
      notificationsOn: true,
      createdAt: new Date(Date.now() - 600),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("subscriptions").get()
  );

  // Playlists
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("playlists").doc("pl1").set({
      userId: BOB_UID,
      title: "Water Hacks",
      videoIds: ["v1"],
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("playlists").doc("pl1").delete()
  );

  // Non-owner cannot delete video; owner can
  await assertFails(bobDb.collection("videos").doc("v1").delete());
  await assertSucceeds(aliceDb.collection("videos").doc("v1").delete());
});

test("CYBER & BOT ATTACK SIMULATION: spoofing, inflation, DoS, IDOR, free booking exploits blocked", async () => {
  const now = new Date(Date.now() - 4000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const attackerDb = testEnv.authenticatedContext("evil_bot_999").firestore();

  // Seed legitimate video & wallet
  await assertSucceeds(
    aliceDb.collection("videos").doc("legit_v1").set({
      ownerId: ALICE_UID,
      visibility: "PUBLIC",
      channelId: ALICE_UID,
      channelName: "JalRaksha Official",
      title: "Eco Hotel Water Audit Guide",
      description: "Full walkthrough.",
      category: "HOTEL_TOURS",
      tags: "#EcoHotel",
      durationSec: 240,
      isShort: false,
      thumbnailKey: "thumb_hotel",
      viewsCount: 0,
      likesCount: 0,
      dislikesCount: 0,
      commentsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("reward_wallet").doc("summary").set({
      userId: ALICE_UID,
      balancePoints: 100,
      totalEarned: 100,
      totalRedeemed: 0,
      reelsCount: 1,
      updatedAt: now,
    })
  );

  // ATTACK 1: View/Like Bot Counter Inflation (+100,000 jump)
  await assertFails(
    attackerDb.collection("videos").doc("legit_v1").update({
      viewsCount: 100000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    attackerDb.collection("videos").doc("legit_v1").update({
      likesCount: 9999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // ATTACK 2: Authorship Spoofing (evil bot impersonating Alice)
  await assertFails(
    attackerDb.collection("videos").doc("spoof_v1").set({
      ownerId: ALICE_UID,
      visibility: "PUBLIC",
      channelId: ALICE_UID,
      channelName: "JalRaksha Official",
      title: "Fake Giveaway Scam",
      description: "Click scam link",
      category: "WATER_SAVING",
      tags: "#scam",
      durationSec: 30,
      isShort: true,
      thumbnailKey: "thumb_ro",
      viewsCount: 0,
      likesCount: 0,
      dislikesCount: 0,
      commentsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    attackerDb.collection("videos").doc("legit_v1").collection("comments").doc("spoof_c1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      text: "Impersonated comment!",
      likesCount: 0,
      createdAt: now,
    })
  );

  // ATTACK 3: DoS Oversized Payload (10KB spam comment & 2KB title)
  await assertFails(
    attackerDb.collection("videos").doc("legit_v1").collection("comments").doc("dos_c1").set({
      authorId: "evil_bot_999",
      authorName: "SpamBot",
      text: "A".repeat(5000),
      likesCount: 0,
      createdAt: now,
    })
  );
  await assertFails(
    attackerDb.collection("videos").doc("dos_v1").set({
      ownerId: "evil_bot_999",
      visibility: "PUBLIC",
      channelId: "evil_bot_999",
      channelName: "SpamBot",
      title: "X".repeat(1000),
      description: "spam",
      category: "WATER_SAVING",
      tags: "#spam",
      durationSec: 30,
      isShort: false,
      thumbnailKey: "thumb_ro",
      viewsCount: 0,
      likesCount: 0,
      dislikesCount: 0,
      commentsCount: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  // ATTACK 4: Schema Poisoning / Privilege Escalation ghost fields
  await assertFails(
    attackerDb.collection("videos").doc("poison_v1").set({
      ownerId: "evil_bot_999",
      visibility: "PUBLIC",
      channelId: "evil_bot_999",
      channelName: "Evil",
      title: "Normal title here",
      description: "desc",
      category: "WATER_SAVING",
      tags: "#tag",
      durationSec: 30,
      isShort: false,
      thumbnailKey: "thumb_ro",
      viewsCount: 0,
      likesCount: 0,
      dislikesCount: 0,
      commentsCount: 0,
      isAdmin: true,
      role: "SUPERADMIN",
      createdAt: now,
      updatedAt: now,
    })
  );

  // ATTACK 5: Wallet Self-Inflation Hack (trying to mint 999,999 free points)
  await assertFails(
    attackerDb.collection("users").doc("evil_bot_999").collection("reward_wallet").doc("summary").set({
      userId: "evil_bot_999",
      balancePoints: 999999,
      totalEarned: 999999,
      totalRedeemed: 0,
      reelsCount: 1,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("reward_wallet").doc("summary").update({
      balancePoints: 5000,
      totalEarned: 5000,
      reelsCount: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("reward_wallet").doc("summary").update({
      balancePoints: 999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // ATTACK 6: Free Hotel Booking Exploit (tampering finalAmountInr or exceeding 50% discount)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookings").doc("free_hack").set({
      userId: ALICE_UID,
      bookingType: "HOTEL_ROOM",
      itemName: "Deluxe Suite",
      guestName: "Hacker",
      dateKey: "2026-12-28",
      timeSlot: "2:00 PM Check-in",
      guestsOrNights: 1,
      baseAmountInr: 2000,
      pointsUsed: 0,
      discountInr: 2000,
      gstInr: 0,
      finalAmountInr: 0,
      status: "CONFIRMED",
      bookingCode: "JR-0000",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("bookings").doc("over50_hack").set({
      userId: ALICE_UID,
      bookingType: "HOTEL_ROOM",
      itemName: "Deluxe Suite",
      guestName: "Hacker",
      dateKey: "2026-12-28",
      timeSlot: "2:00 PM Check-in",
      guestsOrNights: 1,
      baseAmountInr: 2000,
      pointsUsed: 3000,
      discountInr: 1500,
      gstInr: 60,
      finalAmountInr: 560,
      status: "CONFIRMED",
      bookingCode: "JR-0001",
      createdAt: now,
      updatedAt: now,
    })
  );

  // ATTACK 7: IDOR — Attacker modifying or deleting Alice's video
  await assertFails(
    attackerDb.collection("videos").doc("legit_v1").update({
      title: "HACKED TITLE",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(attackerDb.collection("videos").doc("legit_v1").delete());

  // ATTACK 8: Negative counter & future timestamp poisoning
  await assertFails(
    attackerDb.collection("videos").doc("legit_v1").update({
      likesCount: -1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    attackerDb.collection("videos").doc("future_v1").set({
      ownerId: "evil_bot_999",
      visibility: "PUBLIC",
      channelId: "evil_bot_999",
      channelName: "Evil",
      title: "Time travel video",
      description: "future",
      category: "WATER_SAVING",
      tags: "#future",
      durationSec: 20,
      isShort: true,
      thumbnailKey: "thumb_ro",
      viewsCount: 0,
      likesCount: 0,
      dislikesCount: 0,
      commentsCount: 0,
      createdAt: new Date(Date.now() + 3600_000),
      updatedAt: new Date(Date.now() + 3600_000),
    })
  );

  // ATTACK 9: Playlist array bloat DoS (>100 video IDs)
  const hugeList = Array.from({ length: 105 }, (_, i) => `vid_${i}`);
  await assertFails(
    attackerDb.collection("users").doc("evil_bot_999").collection("playlists").doc("bloat").set({
      userId: "evil_bot_999",
      title: "Bloat",
      videoIds: hugeList,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("JalMart Flipkart Store: cart, wishlist, address, order math invariants & reviews enforced", async () => {
  const now = new Date(Date.now() - 4000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceRef = aliceDb.collection("users").doc(ALICE_UID);

  // Cart & wishlist
  await assertSucceeds(
    aliceRef.collection("shop_cart").doc("p_aerator").set({
      userId: ALICE_UID,
      productId: "p_aerator",
      quantity: 2,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceRef.collection("shop_cart").doc("p_bad").set({
      userId: ALICE_UID,
      productId: "p_bad",
      quantity: 99,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceRef.collection("shop_wishlist").doc("p_meter").set({
      userId: ALICE_UID,
      productId: "p_meter",
      createdAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("shop_cart").get());

  // Address validation (10-digit phone & 6-digit Indian pincode)
  await assertSucceeds(
    aliceRef.collection("shop_addresses").doc("addr1").set({
      userId: ALICE_UID,
      fullName: "Aarav Sharma",
      phone: "9876543210",
      pincode: "560038",
      addressLine: "12th Main Road, Indiranagar",
      city: "Bengaluru",
      label: "HOME",
      updatedAt: now,
    })
  );
  await assertFails(
    aliceRef.collection("shop_addresses").doc("addr_bad").set({
      userId: ALICE_UID,
      fullName: "Aarav",
      phone: "12345",
      pincode: "000000",
      addressLine: "Short road",
      city: "Bengaluru",
      label: "HOME",
      updatedAt: now,
    })
  );

  // Valid order with Reel points discount math
  const validOrder = {
    userId: ALICE_UID,
    orderCode: "JM-4920",
    itemCount: 2,
    itemsSummary: "2x Steel Tap Aerator",
    shippingAddress: "Aarav Sharma, 12th Main Road, Bengaluru - 560038",
    paymentMode: "COD",
    subtotalInr: 1000,
    pointsUsed: 200,
    discountInr: 100,
    deliveryFeeInr: 0,
    gstInr: 108,
    finalTotalInr: 1008,
    status: "PLACED",
    dayKey: "2026-12-27",
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(aliceRef.collection("shop_orders").doc("ord1").set(validOrder));

  // Attack: tampered total or >50% discount rejected
  await assertFails(
    aliceRef.collection("shop_orders").doc("ord_hack1").set({
      ...validOrder,
      finalTotalInr: 1,
    })
  );
  await assertFails(
    aliceRef.collection("shop_orders").doc("ord_hack2").set({
      ...validOrder,
      pointsUsed: 1600,
      discountInr: 800,
      finalTotalInr: 308,
    })
  );

  // Cancel transition lock: PLACED -> CANCELLED allowed, reopening denied, delete denied
  await assertSucceeds(
    aliceRef.collection("shop_orders").doc("ord1").update({
      status: "CANCELLED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceRef.collection("shop_orders").doc("ord1").update({
      status: "PLACED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(aliceRef.collection("shop_orders").doc("ord1").delete());

  // Reviews: author create/delete ok, Bob cannot spoof/edit/delete Alice's review
  await assertSucceeds(
    aliceDb.collection("shop_reviews").doc("rev1").set({
      productId: "p_aerator",
      authorId: ALICE_UID,
      authorName: "Aarav",
      rating: 5,
      comment: "Fits perfectly and cut my sink flow in half!",
      createdAt: now,
    })
  );
  await assertSucceeds(bobDb.collection("shop_reviews").get());
  await assertFails(
    bobDb.collection("shop_reviews").doc("rev_spoof").set({
      productId: "p_aerator",
      authorId: ALICE_UID,
      authorName: "Fake Alice",
      rating: 1,
      comment: "Spoofed bad review",
      createdAt: now,
    })
  );
  await assertFails(bobDb.collection("shop_reviews").doc("rev1").delete());
  await assertSucceeds(aliceDb.collection("shop_reviews").doc("rev1").delete());
});

test("JalChat WhatsApp Suite: directory, member-only rooms, messages, statuses, calls & prefs enforced", async () => {
  const now = new Date(Date.now() - 4000);
  const later = new Date(Date.now() + 86400_000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const eveDb = testEnv.authenticatedContext("eve_intruder_7").firestore();

  // Directory discovery (PII-free)
  await assertSucceeds(
    aliceDb.collection("chat_directory").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Aarav Sharma",
      about: "Saving water daily",
      city: "Bengaluru",
      isOnline: true,
      lastSeenAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(bobDb.collection("chat_directory").get());
  await assertFails(
    bobDb.collection("chat_directory").doc(ALICE_UID).update({ displayName: "Hacked" })
  );

  // Direct room between Alice and Bob
  const roomData = {
    roomType: "DIRECT",
    name: "Aarav & Bob",
    description: "Direct chat",
    memberIds: [ALICE_UID, BOB_UID],
    adminIds: [ALICE_UID, BOB_UID],
    lastMessageText: "Hi!",
    lastMessageSenderId: ALICE_UID,
    lastMessageType: "TEXT",
    lastMessageAt: now,
    createdBy: ALICE_UID,
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(aliceDb.collection("chat_rooms").doc("dm_ab").set(roomData));
  await assertSucceeds(bobDb.collection("chat_rooms").doc("dm_ab").get());
  await assertSucceeds(
    bobDb.collection("chat_rooms").where("memberIds", "array-contains", BOB_UID).get()
  );
  // Outsider Eve blocked from reading or writing messages in private room
  await assertFails(eveDb.collection("chat_rooms").doc("dm_ab").get());
  await assertFails(eveDb.collection("chat_rooms").doc("dm_ab").collection("messages").get());

  // Valid message with reply/read/star/reactions fields
  const msgRef = aliceDb.collection("chat_rooms").doc("dm_ab").collection("messages").doc("msg1");
  await assertSucceeds(
    msgRef.set({
      senderId: ALICE_UID,
      senderName: "Aarav Sharma",
      msgType: "TEXT",
      text: "Check today's tank leak reading!",
      replyToId: "",
      replyPreview: "",
      forwarded: false,
      durationSec: 0,
      readBy: [ALICE_UID],
      starredBy: [],
      reactions: {},
      edited: false,
      deletedForEveryone: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Spoof sender blocked
  await assertFails(
    bobDb.collection("chat_rooms").doc("dm_ab").collection("messages").doc("spoof").set({
      senderId: ALICE_UID,
      senderName: "Fake Alice",
      msgType: "TEXT",
      text: "Spoofed!",
      replyToId: "",
      replyPreview: "",
      forwarded: false,
      durationSec: 0,
      readBy: [BOB_UID],
      starredBy: [],
      reactions: {},
      edited: false,
      deletedForEveryone: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob marks message read + reacts + stars (allowed Path C)
  await assertSucceeds(
    bobDb.collection("chat_rooms").doc("dm_ab").collection("messages").doc("msg1").update({
      readBy: [ALICE_UID, BOB_UID],
      starredBy: [BOB_UID],
      reactions: { [BOB_UID]: "👍" },
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Bob CANNOT edit Alice's text
  await assertFails(
    bobDb.collection("chat_rooms").doc("dm_ab").collection("messages").doc("msg1").update({
      text: "Tampered text",
      edited: true,
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  // Alice edits own text, then deletes for everyone
  await assertSucceeds(
    msgRef.update({
      text: "Check today's tank leak reading (updated)",
      edited: true,
      updatedAt: new Date(Date.now() - 1200),
    })
  );
  await assertSucceeds(
    msgRef.update({
      text: "This message was deleted",
      deletedForEveryone: true,
      reactions: {},
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Status 24h story: Alice posts, Bob records view, Bob cannot delete
  await assertSucceeds(
    aliceDb.collection("chat_statuses").doc("st1").set({
      ownerId: ALICE_UID,
      ownerName: "Aarav Sharma",
      text: "Saved 180L today with new aerators!",
      bgTheme: "TEAL",
      viewerIds: [],
      createdAt: now,
      expiresAt: later,
    })
  );
  await assertSucceeds(
    bobDb.collection("chat_statuses").doc("st1").update({ viewerIds: [BOB_UID] })
  );
  await assertFails(bobDb.collection("chat_statuses").doc("st1").delete());

  // Call log: participant-only access
  await assertSucceeds(
    aliceDb.collection("chat_calls").doc("call1").set({
      callerId: ALICE_UID,
      peerId: BOB_UID,
      peerName: "Bob",
      participantIds: [ALICE_UID, BOB_UID],
      callType: "VOICE",
      direction: "OUTGOING",
      durationSec: 42,
      createdAt: now,
    })
  );
  await assertSucceeds(bobDb.collection("chat_calls").doc("call1").get());
  await assertFails(eveDb.collection("chat_calls").doc("call1").get());

  // Private chat prefs: owner only
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("chat_prefs").doc("dm_ab").set({
      userId: ALICE_UID,
      roomId: "dm_ab",
      pinned: true,
      muted: false,
      archived: false,
      unreadCount: 0,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("chat_prefs").doc("dm_ab").get()
  );
});

test("JalMaps Google Maps & Rides: saved_places bounds, ride fare math & status transitions enforced", async () => {
  const now = new Date(Date.now() - 4000);
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceRef = aliceDb.collection("users").doc(ALICE_UID);

  // Saved place valid & invalid coords
  await assertSucceeds(
    aliceRef.collection("saved_places").doc("home1").set({
      userId: ALICE_UID,
      label: "HOME",
      title: "Home Indiranagar",
      address: "100 Feet Road, Indiranagar, Bengaluru",
      lat: 12.9784,
      lng: 77.6408,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    aliceRef.collection("saved_places").doc("bad1").set({
      userId: ALICE_UID,
      label: "HOME",
      title: "Mars",
      address: "Invalid coords",
      lat: 140.0,
      lng: 77.0,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("saved_places").get());

  // Valid ride booking with Reel points math (2 pts = ₹1 off, <=50% fare)
  const rideData = {
    userId: ALICE_UID,
    rideCode: "JM-7842",
    vehicleType: "BIKE",
    pickupLabel: "MG Road Metro",
    pickupLat: 12.9756,
    pickupLng: 77.6066,
    dropLabel: "Indiranagar 100ft Rd",
    dropLat: 12.9784,
    dropLng: 77.6408,
    distanceKm: 4.8,
    etaMins: 14,
    baseFareInr: 100,
    pointsUsed: 60,
    discountInr: 30,
    finalFareInr: 70,
    status: "SEARCHING",
    driverName: "",
    vehicleNo: "",
    dayKey: "2026-12-27",
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(aliceRef.collection("ride_bookings").doc("ride1").set(rideData));

  // Tampered fare / >50% discount rejected
  await assertFails(
    aliceRef.collection("ride_bookings").doc("ride_hack1").set({
      ...rideData,
      finalFareInr: 1,
    })
  );
  await assertFails(
    aliceRef.collection("ride_bookings").doc("ride_hack2").set({
      ...rideData,
      pointsUsed: 160,
      discountInr: 80,
      finalFareInr: 20,
    })
  );

  // Valid state machine transitions SEARCHING -> DRIVER_ASSIGNED -> CANCELLED
  await assertSucceeds(
    aliceRef.collection("ride_bookings").doc("ride1").update({
      status: "DRIVER_ASSIGNED",
      driverName: "Ramesh K",
      vehicleNo: "KA-01-EQ-4821",
      updatedAt: new Date(Date.now() - 2000),
    })
  );
  // Cannot jump directly from DRIVER_ASSIGNED to COMPLETED
  await assertFails(
    aliceRef.collection("ride_bookings").doc("ride1").update({
      status: "COMPLETED",
      updatedAt: new Date(Date.now() - 1500),
    })
  );
  await assertSucceeds(
    aliceRef.collection("ride_bookings").doc("ride1").update({
      status: "CANCELLED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Cannot reopen cancelled ride or delete
  await assertFails(
    aliceRef.collection("ride_bookings").doc("ride1").update({
      status: "SEARCHING",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(aliceRef.collection("ride_bookings").doc("ride1").delete());
});

test("OneFlow Second Brain: owner-only CRUD, strict category/url/date validation", async () => {
  const alice = testEnv.authenticatedContext("alice");
  const bob = testEnv.authenticatedContext("bob");
  const aliceItems = alice.firestore().collection("users").doc("alice").collection("oneflow_items");
  const bobItems = bob.firestore().collection("users").doc("alice").collection("oneflow_items");
  const now = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceItems.doc("item1").set({
      userId: "alice",
      title: "Electricity Bill December",
      summary: "Tata Power bill due 10 Jan for Rs 1480",
      rawText: "Consumer 10293847 Due 2027-01-10 Amount 1480",
      category: "BILLS",
      sourceType: "PHOTO",
      tagsCsv: "bill,electricity,power",
      dueDateIso: "2027-01-10",
      amountInr: 1480,
      refCode: "10293847",
      sourceUrl: "",
      actionTip: "Pay before due date to avoid late fee",
      reminderDone: false,
      pinned: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user read/write blocked
  await assertFails(bobItems.doc("item1").get());
  await assertFails(bobItems.doc("item1").delete());

  // Unsafe URL rejected
  await assertFails(
    aliceItems.doc("item_bad_url").set({
      userId: "alice",
      title: "Bad link",
      summary: "XSS attempt",
      rawText: "",
      category: "IDEAS",
      sourceType: "LINK",
      tagsCsv: "",
      dueDateIso: "",
      amountInr: 0,
      refCode: "",
      sourceUrl: "javascript:alert(1)",
      actionTip: "",
      reminderDone: false,
      pinned: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid update (mark reminder done) & delete
  await assertSucceeds(
    aliceItems.doc("item1").update({
      reminderDone: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(aliceItems.doc("item1").delete());
});

