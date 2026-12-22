package com.edlplan.ui.fragment

import android.animation.Animator
import android.content.Context
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.*
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.core.content.*
import androidx.preference.PreferenceManager
import com.edlplan.framework.easing.Easing
import com.edlplan.framework.support.util.Updater
import com.osudroid.resources.R.*
import com.edlplan.ui.BaseAnimationListener
import com.edlplan.ui.EasingHelper
import com.osudroid.utils.mainThread
import com.reco1l.framework.android.cornerRadius
import com.reco1l.framework.android.dp
import org.anddev.andengine.entity.scene.Scene
import ru.nsu.ccfit.zuev.osu.*
import ru.nsu.ccfit.zuev.osu.helper.StringTable
import ru.nsu.ccfit.zuev.osu.menu.IFilterMenu
import ru.nsu.ccfit.zuev.osu.menu.SongMenu
import ru.nsu.ccfit.zuev.osuplus.R
import ru.nsu.ccfit.zuev.osu.GlobalManager.getInstance as getGlobal

class SearchBarFragment : BaseFragment(), IFilterMenu {
    private var configContext: Context? = null
    private var savedFolder: String? = null
    private var savedFavOnly = false
    private var savedFilter: String? = null
    private var scene: Scene? = null
    private lateinit var filter: EditText
    private var menu: SongMenu? = null
    private lateinit var favoritesOnly: CheckBox
    private lateinit var favoriteFolder: Button
    private lateinit var sortButton: Button
    private lateinit var cheatPanel: LinearLayout
    private lateinit var cheatButton: Button
    private lateinit var cheatAimModeButton: Button
    private lateinit var cheatAimCorrectionStrength: SeekBar
    private lateinit var cheatAimCorrectionValue: TextView
    private lateinit var cheatRelaxHack: CheckBox
    private lateinit var cheatTimewarpEnabled: CheckBox
    private lateinit var cheatTimewarpValue: SeekBar
    private lateinit var cheatTimewarpValueText: TextView
    private lateinit var cheatTimewarpContainer: LinearLayout
    private lateinit var cheatArChangerEnabled: CheckBox
    private lateinit var cheatArChangerValue: SeekBar
    private lateinit var cheatArChangerValueText: TextView
    private lateinit var cheatArChangerContainer: LinearLayout
    private lateinit var cheatCsChangerEnabled: CheckBox
    private lateinit var cheatCsChangerValue: SeekBar
    private lateinit var cheatCsChangerValueText: TextView
    private lateinit var cheatCsChangerContainer: LinearLayout
    private lateinit var cheatHdRemover: CheckBox
    private lateinit var cheatFlRemover: CheckBox
    private val aimModeNames = arrayOf("Off", "Aim Correction", "Maple Aim V1", "Maple Aim V2", "Maple Aim V3", "Silent Aim")
    private val aimModeValues = arrayOf("off", "correction", "v1", "v2", "v3", "silent")
    private var aimModeIndex = 0
    private var updater: Updater? = null

    init {
        isDismissOnBackgroundClick = true
    }

    override val layoutID: Int
        get() = R.layout.search_fragment

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val (folder, favOnly, filter) = restoreState()
        savedFolder = folder
        savedFavOnly = favOnly
        savedFilter = filter
    }

    override fun onLoadView() {
        reloadViewData()
        playOnLoadAnim()

        findViewById<View>(R.id.frg_body)!!.cornerRadius = 14f.dp
    }

    override fun getFilter(): String {
        return filter.text.toString()
    }

    override fun getOrder(): SongMenu.SortOrder {
        val prefs =
            PreferenceManager.getDefaultSharedPreferences(configContext!!)
        val order = prefs.getInt("sortorder", 0)
        return SongMenu.SortOrder.entries[order % SongMenu.SortOrder.entries.size]
    }

    override fun isFavoritesOnly(): Boolean = favoritesOnly.isChecked

    override fun getFavoriteFolder(): String =
        if (StringTable.get(string.favorite_default) == favoriteFolder.text) "" else favoriteFolder.text.toString()

    override fun loadConfig(context: Context?) {
        configContext = context
        mainThread(this::reloadViewData)
    }

    override fun getScene() = scene

    override fun hideMenu() {
        updateUpdater()
        scene = null
        dismiss()
    }

    override fun showMenu(parent: SongMenu?) {
        this.menu = parent!!
        scene = Scene()
        scene!!.isBackgroundEnabled = false
        updater = object : Updater() {
            override fun createEventRunnable(): Runnable =
                Runnable { parent.loadFilter(this@SearchBarFragment) }

            override fun postEvent(r: Runnable?) = parent.scene.postRunnable(r)
        }
        show()
    }

    override fun onDetach() {
        super.onDetach()
        menu?.scene?.postRunnable { menu?.loadFilter(this) }
        menu = null
        scene = null
    }

    override fun onAttach(context: Context) {
        super.onAttach(context)
        reloadViewData()
    }

    override fun dismiss() {
        playEndAnim { super.dismiss() }
        saveState(savedFolder, savedFavOnly, savedFilter)
    }

    private fun reloadViewData() {
        if (isCreated) {
            filter = findViewById(R.id.frg_body)!!
            favoritesOnly = findViewById(R.id.showFav)!!
            sortButton = findViewById(R.id.sortButton)!!
            favoriteFolder = findViewById(R.id.favFolder)!!

            favoritesOnly.setOnCheckedChangeListener { _, isChecked ->
                updateUpdater()
                savedFavOnly = isChecked
            }

            sortButton.setOnClickListener {
                nextOrder()
                updateOrderButton()
                updateUpdater()
            }

            favoriteFolder.setOnClickListener {
                filter.clearFocus()
                context?.getSystemService<InputMethodManager>()?.hideSoftInputFromWindow(filter.windowToken, 0)

                val collectionsManagerFragment = CollectionsManagerFragment()
                collectionsManagerFragment.showToSelectFolder {
                    savedFolder = it
                    favoriteFolder.text = it ?: StringTable.get(string.favorite_default)
                    updateUpdater()
                }
            }

            filter.setOnEditorActionListener { _, _, event ->
                if (event != null && event.keyCode == KeyEvent.KEYCODE_ENTER) {
                    hideMenu()
                    return@setOnEditorActionListener true
                }
                false
            }

            filter.addTextChangedListener(
                object : TextWatcher {
                    override fun beforeTextChanged(
                        s: CharSequence,
                        start: Int,
                        count: Int,
                        after: Int
                    ) {
                    }

                    override fun onTextChanged(
                        s: CharSequence,
                        start: Int,
                        before: Int,
                        count: Int
                    ) {
                    }

                    override fun afterTextChanged(s: Editable) {
                        savedFilter = s.toString()
                        updateUpdater()
                    }
                }
            )

            favoritesOnly.isChecked = savedFavOnly

            if (savedFilter?.isNotEmpty() == true) {
                filter.setText(savedFilter)
            }

            updateOrderButton()
            updateFavFolderText()

            val difficultyAlgorithmButton = findViewById<Button>(R.id.algorithm_button)!!

            difficultyAlgorithmButton.setOnClickListener {

                val currentAlgorithm = Config.getString("difficultyAlgorithm", "0").toInt()

                if (currentAlgorithm == 0) {
                    Config.setString("difficultyAlgorithm", "1")
                    difficultyAlgorithmButton.text = "osu!standard"
                } else {
                    Config.setString("difficultyAlgorithm", "0")
                    difficultyAlgorithmButton.text = "osu!droid"
                }

                getGlobal().songMenu.reloadCurrentSelection()
            }

            if (Config.getString("difficultyAlgorithm", "0").toInt() == 0) {
                difficultyAlgorithmButton.text = "osu!droid"
            } else {
                difficultyAlgorithmButton.text = "osu!standard"
            }

            // Cheat panel setup
            cheatPanel = findViewById(R.id.cheat_panel)!!
            cheatButton = findViewById(R.id.cheat_button)!!
            cheatAimModeButton = findViewById(R.id.cheat_aim_mode_button)!!
            cheatAimCorrectionStrength = findViewById(R.id.cheat_aim_correction_strength)!!
            cheatAimCorrectionValue = findViewById(R.id.cheat_aim_correction_value)!!
            cheatRelaxHack = findViewById(R.id.cheat_relax_hack)!!
            cheatTimewarpEnabled = findViewById(R.id.cheat_timewarp_enabled)!!
            cheatTimewarpValue = findViewById(R.id.cheat_timewarp_value)!!
            cheatTimewarpValueText = findViewById(R.id.cheat_timewarp_value_text)!!
            cheatTimewarpContainer = findViewById(R.id.cheat_timewarp_container)!!
            cheatArChangerEnabled = findViewById(R.id.cheat_ar_changer_enabled)!!
            cheatArChangerValue = findViewById(R.id.cheat_ar_changer_value)!!
            cheatArChangerValueText = findViewById(R.id.cheat_ar_changer_value_text)!!
            cheatArChangerContainer = findViewById(R.id.cheat_ar_changer_container)!!
            cheatCsChangerEnabled = findViewById(R.id.cheat_cs_changer_enabled)!!
            cheatCsChangerValue = findViewById(R.id.cheat_cs_changer_value)!!
            cheatCsChangerValueText = findViewById(R.id.cheat_cs_changer_value_text)!!
            cheatCsChangerContainer = findViewById(R.id.cheat_cs_changer_container)!!
            cheatHdRemover = findViewById(R.id.cheat_hd_remover)!!
            cheatFlRemover = findViewById(R.id.cheat_fl_remover)!!


            // Cheat button toggles panel visibility
            cheatButton.setOnClickListener {
                cheatPanel.visibility = if (cheatPanel.visibility == View.VISIBLE) View.GONE else View.VISIBLE
            }

            // Aim mode cycling
            cheatAimModeButton.setOnClickListener {
                aimModeIndex = (aimModeIndex + 1) % aimModeNames.size
                cheatAimModeButton.text = aimModeNames[aimModeIndex]
                saveCheatString("cheatAimAssist", aimModeValues[aimModeIndex])
            }

            // Initial aim mode state
            val savedMode = Config.getCheatAimAssist()
            aimModeIndex = aimModeValues.indexOf(savedMode).takeIf { it >= 0 } ?: 0
            cheatAimModeButton.text = aimModeNames[aimModeIndex]

            // Aim correction strength seekbar
            cheatAimCorrectionStrength.progress = (Config.getCheatAimCorrectionStrength() * 100).toInt()
            cheatAimCorrectionStrength.setOnSeekBarChangeListener { _, pos ->
                saveCheatInt("cheatAimCorrectionStrength", pos)
            }
            cheatAimCorrectionValue.text = "${Config.getCheatAimCorrectionStrength() * 100}%"

            // Relax hack
            cheatRelaxHack.isChecked = Config.isCheatRelaxHack()
            cheatRelaxHack.setOnCheckedChangeListener { _, isChecked ->
                saveCheatBoolean("cheatRelaxHack", isChecked)
            }

            // Timewarp
            cheatTimewarpEnabled.isChecked = Config.isCheatTimewarpEnabled()
            cheatTimewarpValue.progress = ((Config.getCheatTimewarp() * 100).coerceAtLeast(50)).toInt()
            cheatTimewarpValue.setOnSeekBarChangeListener { _, pos ->
                saveCheatInt("cheatTimewarpValue", (Config.getCheatTimewarp() * 100).coerceAtLeast(50))
            }
            cheatTimewarpValueText.text = "%.2fx".format(Config.getCheatTimewarp())
            cheatTimewarpContainer.visibility = if (cheatTimewarpEnabled.isChecked) View.VISIBLE else View.GONE

            // Timewarp checkbox toggles container and saves preference
            cheatTimewarpEnabled.setOnCheckedChangeListener { _, isChecked ->
                saveCheatBoolean("cheatTimewarpEnabled", isChecked)
                cheatTimewarpContainer.visibility = if (isChecked) View.VISIBLE else View.GONE
            }

            // AR Changer
            cheatArChangerEnabled.isChecked = Config.isCheatArChangerEnabled()
            cheatArChangerValue.progress = (Config.getCheatArChanger() * 100).toInt()
            cheatArChangerValue.setOnSeekBarChangeListener { _, pos ->
                saveCheatInt("cheatArChangerValue", (Config.getCheatArChanger() * 100))
            }
            cheatArChangerValueText.text = "%.2f".format(Config.getCheatArChanger())
            cheatArChangerContainer.visibility = if (cheatArChangerEnabled.isChecked) View.VISIBLE else View.GONE

            // AR Changer checkbox toggles container and saves preference
            cheatArChangerEnabled.setOnCheckedChangeListener { _, isChecked ->
                saveCheatBoolean("cheatArChangerEnabled", isChecked)
                cheatArChangerContainer.visibility = if (isChecked) View.VISIBLE else View.GONE
            }

            // CS Changer
            cheatCsChangerEnabled.isChecked = Config.isCheatCsChangerEnabled()
            cheatCsChangerValue.progress = (Config.getCheatCsChanger() * 100).toInt()
            cheatCsChangerValue.setOnSeekBarChangeListener { _, pos ->
                saveCheatInt("cheatCsChangerValue", (Config.getCheatCsChanger() * 100))
            }
            cheatCsChangerValueText.text = "%.2f".format(Config.getCheatCsChanger())
            cheatCsChangerContainer.visibility = if (cheatCsChangerEnabled.isChecked) View.VISIBLE else View.GONE

            // CS Changer checkbox toggles container and saves preference
            cheatCsChangerEnabled.setOnCheckedChangeListener { _, isChecked ->
                saveCheatBoolean("cheatCsChangerEnabled", isChecked)
                cheatCsChangerContainer.visibility = if (isChecked) View.VISIBLE else View.GONE
            }

            // HD Remover
            cheatHdRemover.isChecked = Config.isCheatHdRemover()
            cheatHdRemover.setOnCheckedChangeListener { _, isChecked ->
                saveCheatBoolean("cheatHdRemover", isChecked)
            }

            // FL Remover
            cheatFlRemover.isChecked = Config.isCheatFlRemover()
            cheatFlRemover.setOnCheckedChangeListener { _, isChecked ->
                saveCheatBoolean("cheatFlRemover", isChecked)
            }
        }
    }

    private fun saveCheatString(key: String, value: String) {
        val editor = PreferenceManager.getDefaultSharedPreferences(context!!).edit()
        editor.putString(key, value).apply()
        Config.reloadCheatConfig(context)
    }

    private fun saveCheatInt(key: String, value: Int) {
        val editor = PreferenceManager.getDefaultSharedPreferences(context!!).edit()
        editor.putInt(key, value).apply()
        Config.reloadCheatConfig(context)
    }

    private fun saveCheatBoolean(key: String, value: Boolean) {
        val editor = PreferenceManager.getDefaultSharedPreferences(context!!).edit()
        editor.putBoolean(key, value).apply()
        Config.reloadCheatConfig(context)
    }

    private fun playOnLoadAnim() {

        val options = findViewById<View>(R.id.options)!!
        options.alpha = 0f
        options.translationY = -400f
        options.animate().cancel()
        options.animate()
            .alpha(1f)
            .translationY(0f)
            .setInterpolator(EasingHelper.asInterpolator(Easing.InOutQuad))
            .setDuration(300)
            .start()

        val body = findViewById<View>(R.id.frg_body)!!
        body.alpha = 0f
        body.translationY = -400f
        body.animate().cancel()
        body.animate()
            .alpha(1f)
            .translationY(0f)
            .setInterpolator(EasingHelper.asInterpolator(Easing.InOutQuad))
            .setDuration(300)
            .start()

        playBackgroundHideInAnim(150)
    }

    private fun playEndAnim(action: () -> Unit) {

        if (isCreated) {
            val options = findViewById<View>(R.id.options)!!
            options.animate().cancel()
            options.animate()
                .alpha(0f)
                .translationY(-400f)
                .setInterpolator(EasingHelper.asInterpolator(Easing.InOutQuad))
                .setDuration(300)
                .start()

            val body = findViewById<View>(R.id.frg_body)!!
            body.animate().cancel()
            body.animate()
                .alpha(0f)
                .translationY(-400f)
                .setInterpolator(EasingHelper.asInterpolator(Easing.InOutQuad))
                .setDuration(300)
                .setListener(
                    object : BaseAnimationListener() {
                        override fun onAnimationEnd(animation: Animator) {
                            action()
                        }
                    }
                )
                .start()
            playBackgroundHideOutAnim(150)
        } else {
            action()
        }
    }

    private fun updateOrderButton() {
        val s = when (order) {
            SongMenu.SortOrder.Title -> StringTable.get(string.menu_search_sort_title)
            SongMenu.SortOrder.Artist -> StringTable.get(string.menu_search_sort_artist)
            SongMenu.SortOrder.Creator -> StringTable.get(string.menu_search_sort_creator)
            SongMenu.SortOrder.Date -> StringTable.get(string.menu_search_sort_date)
            SongMenu.SortOrder.Bpm -> StringTable.get(string.menu_search_sort_bpm)
            SongMenu.SortOrder.DroidStars -> StringTable.get(string.menu_search_sort_droid_stars)
            SongMenu.SortOrder.StandardStars -> StringTable.get(string.menu_search_sort_standard_stars)
            SongMenu.SortOrder.Length -> StringTable.get(string.menu_search_sort_length)
        }

        sortButton.text = s
    }

    private fun updateFavFolderText() {
        favoriteFolder.text =
            savedFolder.orEmpty().ifEmpty { StringTable.get(string.favorite_default) }
    }

    private fun nextOrder() {
        var order = order
        order = SongMenu.SortOrder.entries.toTypedArray()[(order.ordinal + 1) % SongMenu.SortOrder.entries.size]
        saveOrder(order)
    }

    private fun saveOrder(order: SongMenu.SortOrder) {
        PreferenceManager
            .getDefaultSharedPreferences(configContext!!)
            .edit()
            .putInt("sortorder", order.ordinal)
            .commit()
    }

    private fun updateUpdater() {
        updater?.update()
    }

    // Due to how the fragment lifecycle works in this context, the state needs to be saved manually
    private companion object {
        var folder: String? = null
        var favOnly = false
        var filter: String? = null

        fun saveState(savedFolder: String?, savedFavOnly: Boolean, savedFilter: String?) {
            folder = savedFolder
            favOnly = savedFavOnly
            filter = savedFilter
        }

        fun restoreState() = Triple(folder, favOnly, filter)
    }
}