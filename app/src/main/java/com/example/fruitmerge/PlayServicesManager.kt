package com.example.fruitmerge

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.gms.games.PlayGames

object PlayServicesManager {
    private const val TAG = "PlayServicesManager"
    private const val LEADERBOARD_ID = "YOUR_LEADERBOARD_ID" // Replace with actual ID

    fun initialize(activity: Activity) {
        PlayGames.getGamesSignInClient(activity).signIn().addOnCompleteListener { task ->
            if (task.isSuccessful) {
                Log.d(TAG, "Play Games signed in successfully")
            } else {
                Log.e(TAG, "Play Games sign in failed", task.exception)
            }
        }
    }

    fun submitScore(activity: Activity, score: Int) {
        PlayGames.getLeaderboardsClient(activity)
            .submitScore(LEADERBOARD_ID, score.toLong())
    }
}
