package com.example.vitalband.ConecxionBluethoot

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.example.vitalband.R

class FilterInfoFragment : Fragment() {
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        // Crearemos un XML sencillo para explicar el filtro matemático
        return inflater.inflate(R.layout.fragment_filter_info, container, false)
    }
}