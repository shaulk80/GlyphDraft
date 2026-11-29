package com.glyphdraft.engine.net

import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** Whether this failure means that the server was not reached, or stopped answering. */
internal fun IOException.isUnreachable(): Boolean =
    this is UnknownHostException || this is NoRouteToHostException || this is SocketTimeoutException || this is ConnectException
